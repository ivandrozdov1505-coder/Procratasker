package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.Task
import com.example.data.TaskPriority
import com.example.data.TaskRepository
import com.example.data.GamificationProfile
import com.example.utils.ReminderManager
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Calendar

enum class SortOption(val displayName: String) {
    BY_PRIORITY("По приоритету"),
    BY_DATE_CREATED("По дате созд."),
    BY_DUE_DATE("По сроку")
}

enum class StatusFilter(val displayName: String) {
    ALL("Все"),
    ACTIVE("Активные"),
    COMPLETED("Выполненные")
}

class TaskViewModel(
    private val repository: TaskRepository,
    private val reminderManager: ReminderManager
) : ViewModel() {

    // Inputs for search, category filter, status filter, and sorting
    val searchQuery = MutableStateFlow("")
    val selectedCategory = MutableStateFlow("Все")
    val selectedStatus = MutableStateFlow(StatusFilter.ALL)
    val selectedSort = MutableStateFlow(SortOption.BY_PRIORITY)

    // Reactive Gamification Profile Flow
    val gamificationProfile: StateFlow<GamificationProfile> = repository.gamificationProfile
        .map { it ?: GamificationProfile() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = GamificationProfile()
        )

    val xpGainedEvents = MutableSharedFlow<Int>(extraBufferCapacity = 64)
    val toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val confettiEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 64)

    // Combined Flow containing final list of tasks based on all filters, sorts and Focus Mode
    val filteredTasks: StateFlow<List<Task>> = combine(
        combine(repository.allTasks, gamificationProfile) { tasks, profile ->
            if (profile.focusModeActive) {
                tasks.filter { it.isCompleted || it.priorityLevel > TaskPriority.LOW.level }
            } else {
                tasks
            }
        },
        searchQuery,
        selectedCategory,
        selectedStatus,
        selectedSort
    ) { tasks, query, category, status, sort ->
        var list = tasks

        // 1. Search Query filter
        if (query.isNotBlank()) {
            list = list.filter {
                it.title.contains(query, ignoreCase = true) ||
                        it.description.contains(query, ignoreCase = true)
            }
        }

        // 2. Category Filter
        if (category != "Все") {
            list = list.filter { it.category == category }
        }

        // 3. Status Filter (Active / Completed / All)
        list = when (status) {
            StatusFilter.ALL -> list
            StatusFilter.ACTIVE -> list.filter { !it.isCompleted }
            StatusFilter.COMPLETED -> list.filter { it.isCompleted }
        }

        // 4. Sort Ordering
        list = when (sort) {
            SortOption.BY_PRIORITY -> {
                list.sortedWith(
                    compareBy<Task> { it.isCompleted }
                        .thenByDescending { it.priorityLevel }
                        .thenByDescending { it.createdAt }
                )
            }
            SortOption.BY_DATE_CREATED -> {
                list.sortedWith(
                    compareBy<Task> { it.isCompleted }
                        .thenByDescending { it.createdAt }
                )
            }
            SortOption.BY_DUE_DATE -> {
                list.sortedWith(
                    compareBy<Task> { it.isCompleted }
                        .thenBy { it.dueDate ?: Long.MAX_VALUE }
                        .thenByDescending { it.priorityLevel }
                )
            }
        }

        list
    }.flowOn(Dispatchers.Default)
    .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Task counts for statistics banner
    val taskStats: StateFlow<TaskStats> = repository.allTasks
        .map { tasks ->
            val total = tasks.size
            val completed = tasks.count { it.isCompleted }
            val active = total - completed
            val highPriority = tasks.count { !it.isCompleted && it.priority == TaskPriority.HIGH }
            val percentage = if (total > 0) (completed.toFloat() / total * 100).toInt() else 0
            TaskStats(total, completed, active, highPriority, percentage)
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = TaskStats()
        )

    // XP Accrual Helper
    private fun grantXp(profile: GamificationProfile, baseAmount: Int): GamificationProfile {
        val multiplier = if (profile.isBoostActive()) profile.boostMultiplier else 1.0f
        val multipliedAmount = (baseAmount * multiplier).toInt()
        
        if (multipliedAmount > 0) {
            viewModelScope.launch {
                xpGainedEvents.emit(multipliedAmount)
            }
        }
        
        var newXp = profile.currentXp + multipliedAmount
        val newTotalXp = profile.totalXp + multipliedAmount
        
        var currentLevel = profile.level
        // Dynamic formula: each level needs level * 100 XP to level up
        while (newXp >= currentLevel * 100) {
            newXp -= currentLevel * 100
            currentLevel++
        }
        
        // Count completions towards active investments
        var updatedTasksCompleted = profile.tasksCompletedSinceInvestment
        if (profile.isInvestmentActive()) {
            updatedTasksCompleted++
        }

        return profile.copy(
            currentXp = newXp,
            totalXp = newTotalXp,
            level = currentLevel,
            tasksCompletedSinceInvestment = updatedTasksCompleted
        )
    }

    // Actions
    fun addTask(
        title: String,
        description: String,
        priority: TaskPriority,
        category: String,
        dueDate: Long?,
        isImportant: Boolean,
        isUrgent: Boolean
    ) {
        viewModelScope.launch {
            val profile = gamificationProfile.value
            val currentTime = System.currentTimeMillis()
            val todayStr = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(currentTime))
            val lastAddedStr = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(profile.lastTaskAddedDate))
            val isNewDay = todayStr != lastAddedStr

            val newCount = if (isNewDay) 1 else profile.dailyTaskAddedCount + 1
            if (newCount > 20) {
                toastEvents.emit("Вы исчерпали лимит создания задач на сегодня (максимум 20 в день)!")
                return@launch
            }

            val task = Task(
                title = title.trim(),
                description = description.trim(),
                priorityLevel = priority.level,
                category = category,
                dueDate = dueDate,
                isImportant = isImportant,
                isUrgent = isUrgent
            )
            val id = repository.insert(task)
            reminderManager.scheduleReminder(task.copy(id = id.toInt()))

            // XP ACCRUAL: +1 XP for adding a task (limit of 5 per day to prevent spam)
            if (newCount <= 5) {
                val updatedProfile = grantXp(profile, 1).copy(
                    dailyTaskAddedCount = newCount,
                    lastTaskAddedDate = currentTime
                )
                repository.updateProfile(updatedProfile)
            } else {
                val updatedProfile = profile.copy(
                    dailyTaskAddedCount = newCount,
                    lastTaskAddedDate = currentTime
                )
                repository.updateProfile(updatedProfile)
            }
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch {
            repository.update(task)
            reminderManager.scheduleReminder(task)
        }
    }

    fun toggleTaskCompletion(task: Task, completedInFocusMode: Boolean = false) {
        if (task.isCompleted) {
            viewModelScope.launch {
                toastEvents.emit("Выполненную задачу нельзя вернуть в список активных!")
            }
            return
        }
        viewModelScope.launch {
            val updatedTask = task.copy(isCompleted = true)
            repository.update(updatedTask)
            reminderManager.cancelReminder(updatedTask)

            // XP ACCRUAL on task completion
            val profile = gamificationProfile.value
            val currentTime = System.currentTimeMillis()

            // Date tracking
            val format = SimpleDateFormat("yyyyMMdd", Locale.US)
            val todayStr = format.format(Date(currentTime))
            val lastCompletedStr = if (profile.lastTaskCompletedDate > 0L) format.format(Date(profile.lastTaskCompletedDate)) else ""
            val isNewDay = todayStr != lastCompletedStr

            val yesterdayCal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -1)
            }
            val yesterdayStr = format.format(yesterdayCal.time)
            val lastActiveStr = if (profile.lastActiveDate > 0L) format.format(Date(profile.lastActiveDate)) else ""

            // Streak preservation: check if yesterday was completed or today already is active
            val streakPreserved = lastActiveStr == todayStr || lastActiveStr == yesterdayStr
            var activeStreakCount = if (streakPreserved) profile.streakCount else 0

            // Reset daily stats if it is a new day
            var currentDailyCompleted = if (isNewDay) 0 else profile.dailyTaskCompletedCount
            var currentDailyXpEarned = if (isNewDay) 0 else profile.dailyXpEarned

            val completedTodayIndex = currentDailyCompleted + 1

            // 2. Diminishing returns base XP calculation
            val baseXp = when {
                completedTodayIndex <= 10 -> {
                    // First 10 tasks: Full XP
                    when (task.priority) {
                        TaskPriority.LOW -> 10
                        TaskPriority.MEDIUM -> 25
                        TaskPriority.HIGH -> 75
                    }
                }
                completedTodayIndex <= 30 -> {
                    // 11-30 tasks: 2-3 XP (3 XP for Low/Medium, 5 XP for High)
                    if (task.priority == TaskPriority.HIGH) 5 else 3
                }
                else -> {
                    // After 30 tasks: almost nothing
                    1
                }
            }

            // Same-day completion bonus: +5 XP
            val isSameDay = format.format(Date(currentTime)) == format.format(Date(task.createdAt))
            val sameDayBonus = if (isSameDay) 5 else 0

            // 3. Quality/Major Task Bonuses
            var qualityBonus = 0
            if (completedInFocusMode) {
                qualityBonus += 20 // Focus Mode Bonus
            }
            if (task.dueDate != null) {
                qualityBonus += 15 // Deadline Bonus
            }
            if (task.isImportant && task.isUrgent) {
                qualityBonus += 25 // Eisenhower Quadrant I Bonus
            }
            // Duration/Time investment (>25 minutes elapsed since task creation)
            if (currentTime - task.createdAt > 25 * 60 * 1000L) {
                qualityBonus += 30 // Deep Focus / Long-running task Bonus
            }

            val totalBaseXpToGrant = baseXp + sameDayBonus + qualityBonus

            // Task Series (Streak) Bonus: consecutive task completions
            val seriesMultiplier = when {
                activeStreakCount >= 10 -> 1.50f // +50% Series
                activeStreakCount >= 5 -> 1.25f  // +25% Series
                activeStreakCount >= 3 -> 1.10f  // +10% Series
                else -> 1.00f
            }

            val finalXpGranted = (totalBaseXpToGrant * seriesMultiplier).toInt()

            // Update today's totals
            val newDailyCompleted = completedTodayIndex
            val newDailyXpEarned = currentDailyXpEarned + finalXpGranted

            // 5. Meaningful Day Series Streak Check
            // 30 XP minimum OR 3 completed tasks today
            val isMeaningfulToday = newDailyXpEarned >= 30 || newDailyCompleted >= 3
            val previouslyMeaningful = currentDailyXpEarned >= 30 || currentDailyCompleted >= 3
            val justReachedDailyGoal = isMeaningfulToday && !previouslyMeaningful
            var newLastActiveDate = profile.lastActiveDate
            
            if (isMeaningfulToday && lastActiveStr != todayStr) {
                // Pushed streak forward!
                activeStreakCount += 1
                newLastActiveDate = currentTime
                toastEvents.emit("Осмысленный день! Серия продлена до $activeStreakCount дней 🔥")
            }

            val profileWithXp = grantXp(profile, finalXpGranted)
            val updatedProfile = profileWithXp.copy(
                streakCount = activeStreakCount,
                lastActiveDate = newLastActiveDate,
                dailyTaskCompletedCount = newDailyCompleted,
                dailyXpEarned = newDailyXpEarned,
                lastTaskCompletedDate = currentTime
            )
            repository.updateProfile(updatedProfile)

            if (justReachedDailyGoal || task.isImportant || task.priority == TaskPriority.HIGH) {
                confettiEvents.emit(Unit)
            }
        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            repository.delete(task)
            reminderManager.cancelReminder(task)
        }
    }

    fun deleteById(id: Int) {
        viewModelScope.launch {
            repository.deleteById(id)
            reminderManager.cancelReminder(Task(id = id, title = ""))
        }
    }

    // --- GAMIFICATION XP ECONOMY METHODS ---

    // 2.1 Cosmetic Theme Selections & Purchases
    fun selectTheme(themeName: String) {
        viewModelScope.launch {
            val profile = gamificationProfile.value
            if (profile.isThemeUnlocked(themeName)) {
                repository.updateProfile(profile.copy(activeTheme = themeName))
            }
        }
    }

    fun purchaseTheme(themeName: String, cost: Int): Boolean {
        val profile = gamificationProfile.value
        if (profile.currentXp >= cost && !profile.isThemeUnlocked(themeName)) {
            viewModelScope.launch {
                val newUnlocked = "${profile.unlockedThemes},$themeName"
                repository.updateProfile(
                    profile.copy(
                        currentXp = profile.currentXp - cost,
                        unlockedThemes = newUnlocked,
                        activeTheme = themeName
                    )
                )
            }
            return true
        }
        return false
    }

    // 2.2 Chaos Purchases
    fun playSlotMachine(onResult: (Int, String) -> Unit) {
        viewModelScope.launch {
            val profile = gamificationProfile.value
            val cost = 20
            if (profile.currentXp >= cost) {
                // Deduct cost immediately so the user can't spam it and go into negative without waiting
                val profileAfterDeduct = profile.copy(currentXp = profile.currentXp - cost)
                repository.updateProfile(profileAfterDeduct)
                
                // Simulate spin delay
                kotlinx.coroutines.delay(800)
                
                val profileNow = gamificationProfile.value // fetch latest in case it changed
                
                val roll = (1..100).random()
                val (winnings, message) = when {
                    roll <= 50 -> Pair(0, "Ничего 😢")
                    roll <= 80 -> Pair(16, "Утешительный приз! (x0.8)")
                    roll <= 95 -> Pair(30, "Выигрыш! (x1.5)")
                    roll <= 99 -> Pair(60, "КРУПНЫЙ КУШ! (x3)")
                    else -> Pair(200, "ДЖЕКПОТ!!! 🎰")
                }
                
                val finalProfile = if (winnings > 0) grantXp(profileNow, winnings) else profileNow
                repository.updateProfile(finalProfile)
                
                onResult(winnings, message)
            } else {
                onResult(-1, "Недостаточно XP для спина")
            }
        }
    }

    fun buyRandomChaosTask() {
        viewModelScope.launch {
            val profile = gamificationProfile.value
            val cost = 20
            if (profile.currentXp >= cost) {
                val challenges = listOf(
                    "Сделать 15-минутную разминку для глаз 👁️",
                    "Выпить стакан чистой воды прямо сейчас 💧",
                    "Почистить рабочий стол от ненужного хлама 📂",
                    "Записать 3 главные цели на следующую неделю 📝",
                    "Сделать 10 глубоких вдохов перед работой 🧘"
                )
                val randomChallenge = challenges.random()
                val challengeTask = Task(
                    title = "🔥 ЧЕЛЛЕНДЖ: $randomChallenge",
                    description = "Специальное задание хаоса для поддержания фокуса и энергии!",
                    priorityLevel = TaskPriority.HIGH.level,
                    category = "Челлендж",
                    isImportant = true
                )
                repository.insert(challengeTask)
                repository.updateProfile(
                    profile.copy(currentXp = profile.currentXp - cost)
                )
            }
        }
    }

    fun replaceTaskWithImportant(task: Task) {
        viewModelScope.launch {
            val profile = gamificationProfile.value
            val cost = 15
            if (profile.currentXp >= cost) {
                val updatedTask = task.copy(
                    priorityLevel = TaskPriority.HIGH.level,
                    isImportant = true
                )
                repository.update(updatedTask)
                repository.updateProfile(
                    profile.copy(currentXp = profile.currentXp - cost)
                )
            }
        }
    }

    fun shuffleAllPriorities(activeTasks: List<Task>) {
        viewModelScope.launch {
            val profile = gamificationProfile.value
            val cost = 10
            if (profile.currentXp >= cost && activeTasks.isNotEmpty()) {
                val priorities = listOf(TaskPriority.LOW.level, TaskPriority.MEDIUM.level, TaskPriority.HIGH.level)
                activeTasks.forEach { task ->
                    if (!task.isCompleted) {
                        repository.update(task.copy(priorityLevel = priorities.random()))
                    }
                }
                repository.updateProfile(
                    profile.copy(currentXp = profile.currentXp - cost)
                )
            }
        }
    }

    // 2.3 Strategy Investments
    fun startInvestment(amount: Int) {
        viewModelScope.launch {
            val profile = gamificationProfile.value
            if (profile.currentXp >= amount && !profile.isInvestmentActive()) {
                val requiredTasks = when (amount) {
                    100 -> 3
                    250 -> 5
                    500 -> 10
                    else -> 5
                }
                repository.updateProfile(
                    profile.copy(
                        currentXp = profile.currentXp - amount,
                        investedAmount = amount,
                        investmentStartTime = System.currentTimeMillis(),
                        investmentDurationMs = 24 * 60 * 60 * 1000,
                        tasksCompletedSinceInvestment = 0,
                        tasksRequiredForInvestment = requiredTasks
                    )
                )
            }
        }
    }

    fun claimInvestment() {
        viewModelScope.launch {
            val profile = gamificationProfile.value
            if (profile.isInvestmentActive()) {
                val completed = profile.tasksCompletedSinceInvestment
                val required = profile.tasksRequiredForInvestment
                
                // Yield factor based on user activity during investment period:
                // High activity (completed >= required) -> +30% yield
                // Medium activity (completed >= required/2) -> +10% yield
                // Low activity (completed < required/2) -> -10% penalty
                val yieldFactor = when {
                    completed >= required -> 1.30f
                    completed >= required / 2 -> 1.10f
                    else -> 0.90f
                }
                
                val returnedXp = (profile.investedAmount * yieldFactor).toInt()
                val updatedProfile = grantXp(profile, returnedXp).copy(
                    investedAmount = 0,
                    investmentStartTime = 0L,
                    investmentDurationMs = 0L,
                    tasksCompletedSinceInvestment = 0,
                    tasksRequiredForInvestment = 0
                )
                repository.updateProfile(updatedProfile)
            }
        }
    }

    // 2.4 Future Time Control Hacks
    fun buyXpBoost() {
        viewModelScope.launch {
            val profile = gamificationProfile.value
            val cost = 50
            if (profile.currentXp >= cost) {
                val expiresAt = System.currentTimeMillis() + 24 * 60 * 60 * 1000 // 24h boost
                repository.updateProfile(
                    profile.copy(
                        currentXp = profile.currentXp - cost,
                        boostMultiplier = 1.20f,
                        boostExpiresAt = expiresAt
                    )
                )
            }
        }
    }

    fun toggleFocusMode() {
        viewModelScope.launch {
            val profile = gamificationProfile.value
            if (profile.focusModeActive) {
                repository.updateProfile(profile.copy(focusModeActive = false))
            } else {
                val cost = 15
                if (profile.currentXp >= cost) {
                    repository.updateProfile(
                        profile.copy(
                            currentXp = profile.currentXp - cost,
                            focusModeActive = true
                        )
                    )
                }
            }
        }
    }

    fun freezeOverdue() {
        viewModelScope.launch {
            val profile = gamificationProfile.value
            val cost = 40
            if (profile.currentXp >= cost) {
                // Freezes streaks by simulating immediate daily activity
                repository.updateProfile(
                    profile.copy(
                        currentXp = profile.currentXp - cost,
                        lastActiveDate = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun postponeTaskWithStreakSave(task: Task) {
        viewModelScope.launch {
            val profile = gamificationProfile.value
            val cost = 30
            if (profile.currentXp >= cost) {
                val updatedTask = task.copy(
                    dueDate = (task.dueDate ?: System.currentTimeMillis()) + 24 * 60 * 60 * 1000
                )
                repository.update(updatedTask)
                repository.updateProfile(
                    profile.copy(currentXp = profile.currentXp - cost)
                )
            }
        }
    }
}

data class TaskStats(
    val total: Int = 0,
    val completed: Int = 0,
    val active: Int = 0,
    val uncompletedHighPriority: Int = 0,
    val completionPercentage: Int = 0
)

class TaskViewModelFactory(
    private val repository: TaskRepository,
    private val reminderManager: ReminderManager
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TaskViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return TaskViewModel(repository, reminderManager) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
