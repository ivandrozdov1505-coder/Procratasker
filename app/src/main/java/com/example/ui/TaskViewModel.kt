package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.Task
import com.example.data.TaskPriority
import com.example.data.TaskRepository
import com.example.data.GamificationProfile
import com.example.data.Subtask
import com.example.utils.ReminderManager
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Calendar
import android.content.Context
import android.util.Log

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
    private val context: Context,
    private val repository: TaskRepository,
    private val reminderManager: ReminderManager,
    private val backupManager: com.example.utils.BackupManager
) : ViewModel() {
    private val cloudSyncManager = com.example.utils.CloudSyncManager(context)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Determine if Room database is empty
                val currentTasks = repository.allTasks.first()
                val currentProfile = repository.gamificationProfile.first()
                
                val isDbEmpty = currentTasks.isEmpty() && (currentProfile == null || (currentProfile.level == 1 && currentProfile.currentXp == 0 && currentProfile.totalXp == 0))
                
                if (isDbEmpty) {
                    var restoredFromCloud = false
                    val email = googleUserEmail.value
                    if (isGoogleLoggedIn.value && email != null) {
                        try {
                            val cloudData = cloudSyncManager.fetchFromCloud(email)
                            if (cloudData != null) {
                                val parsed = backupManager.parseBackupJsonString(cloudData)
                                if (parsed != null) {
                                    val (tasks, profile) = parsed
                                    if (tasks.isNotEmpty() || profile != null) {
                                        Log.d("TaskViewModel", "Restoring ${tasks.size} tasks and profile from cloud on startup...")
                                        tasks.forEach { repository.insert(it) }
                                        if (profile != null) repository.updateProfile(profile)
                                        toastEvents.emit("Данные успешно синхронизированы из облака!")
                                        restoredFromCloud = true
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            Log.e("TaskViewModel", "Error fetching from cloud on startup", e)
                        }
                    }

                    if (!restoredFromCloud) {
                        val backup = backupManager.loadBackup()
                        if (backup != null) {
                            val (tasks, profile) = backup
                            if (tasks.isNotEmpty() || profile != null) {
                                Log.d("TaskViewModel", "Restoring ${tasks.size} tasks and profile from local backup...")
                                tasks.forEach { task ->
                                    repository.insert(task)
                                }
                                if (profile != null) {
                                    repository.updateProfile(profile)
                                }
                                toastEvents.emit("Данные успешно восстановлены из локальной копии!")
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("TaskViewModel", "Error restoring from backup on startup", e)
            }

            // Continuously observe changes and save backup in background
            combine(repository.allTasks, repository.gamificationProfile) { t, p ->
                Pair(t, p)
            }.collectLatest { (t, p) ->
                try {
                    if (t.isNotEmpty() || p != null) {
                        val profile = p ?: GamificationProfile()
                        backupManager.saveBackup(t, profile)
                        
                        // Sync to Cloud
                        val email = googleUserEmail.value
                        if (isGoogleLoggedIn.value && email != null) {
                            val jsonStr = backupManager.getBackupJsonString(t, profile)
                            cloudSyncManager.syncToCloud(email, jsonStr)
                        }
                    }
                } catch (e: Exception) {
                    Log.e("TaskViewModel", "Error autosaving backup", e)
                }
            }
        }
    }

    fun resetAllData() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                backupManager.deleteBackup()
                repository.deleteAllTasks()
                repository.deleteGamificationProfile()
                toastEvents.emit("Все данные успешно сброшены!")
                confettiEvents.emit(Unit)
            } catch (e: Exception) {
                Log.e("TaskViewModel", "Error resetting all data", e)
                toastEvents.emit("Ошибка при сбросе данных")
            }
        }
    }

    // Google Auth States
    private val sharedPrefs = context.getSharedPreferences("todozen_auth_prefs", Context.MODE_PRIVATE)
    
    val googleUserEmail = MutableStateFlow<String?>(sharedPrefs.getString("user_email", null))
    val googleUserName = MutableStateFlow<String?>(sharedPrefs.getString("user_name", null))
    val googleUserPhotoUrl = MutableStateFlow<String?>(sharedPrefs.getString("user_photo_url", null))
    val isGoogleLoggedIn = MutableStateFlow<Boolean>(sharedPrefs.getBoolean("is_logged_in", false))

    fun loginWithGoogle(email: String, name: String, photoUrl: String? = null) {
        sharedPrefs.edit().apply {
            putString("user_email", email)
            putString("user_name", name)
            putString("user_photo_url", photoUrl)
            putBoolean("is_logged_in", true)
            apply()
        }
        googleUserEmail.value = email
        googleUserName.value = name
        googleUserPhotoUrl.value = photoUrl
        isGoogleLoggedIn.value = true
        
        viewModelScope.launch(Dispatchers.IO) {
            val welcomeText = "Добро пожаловать в TodoZen, $name ($email)! 🌌 Подключение через Google аккаунт успешно верифицировано. Все системные операции и ИИ-помощник Gemini теперь доступны в вашем профиле."
            val updatedHistory = chatMessages.value.toMutableList()
            updatedHistory.add(ChatMessage("model", welcomeText))
            chatMessages.value = updatedHistory
            toastEvents.emit("Вы вошли как $name. Синхронизация данных...")

            // Try to download data from Cloud Sync
            val cloudData = cloudSyncManager.fetchFromCloud(email)
            if (cloudData != null) {
                val parsed = backupManager.parseBackupJsonString(cloudData)
                if (parsed != null) {
                    val (tasks, profile) = parsed
                    if (tasks.isNotEmpty() || profile != null) {
                        Log.d("TaskViewModel", "Restoring ${tasks.size} tasks from cloud backup...")
                        repository.deleteAllTasks()
                        tasks.forEach { task ->
                            repository.insert(task)
                        }
                        if (profile != null) {
                            repository.updateProfile(profile)
                        }
                        toastEvents.emit("Данные успешно синхронизированы из облака!")
                    }
                }
            } else {
                // If cloud data is null, perform an initial sync to upload local data
                val t = repository.allTasks.first()
                val p = repository.gamificationProfile.first() ?: GamificationProfile()
                val jsonStr = backupManager.getBackupJsonString(t, p)
                cloudSyncManager.syncToCloud(email, jsonStr)
                toastEvents.emit("Локальные данные отправлены в облако.")
            }
        }
    }

    fun logoutFromGoogle() {
        sharedPrefs.edit().clear().apply()
        googleUserEmail.value = null
        googleUserName.value = null
        googleUserPhotoUrl.value = null
        isGoogleLoggedIn.value = false
        
        viewModelScope.launch {
            toastEvents.emit("Вы успешно вышли из Google")
        }
    }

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
    val completionReport = MutableStateFlow<TaskCompletionReport?>(null)
    val allTasks = repository.allTasks

    fun clearCompletionReport() {
        completionReport.value = null
    }

    // Combined Flow containing final list of tasks based on all filters, sorts and Focus Mode
    @OptIn(kotlinx.coroutines.FlowPreview::class)
    val filteredTasks: StateFlow<List<Task>> = combine(
        combine(repository.allTasks, gamificationProfile) { tasks, profile ->
            if (profile.focusModeActive) {
                tasks.filter { it.isCompleted || it.priorityLevel > TaskPriority.LOW.level }
            } else {
                tasks
            }
        },
        searchQuery.debounce(300L),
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
        isUrgent: Boolean,
        subtasks: List<Subtask> = emptyList(),
        linkedTaskIds: List<Int> = emptyList()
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
            ).withSubtasks(subtasks).withLinkedTasks(linkedTaskIds)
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

    fun postponeTask(task: Task) {
        viewModelScope.launch {
            val profile = gamificationProfile.value
            val cost = 5
            if (profile.currentXp >= cost) {
                val updatedProfile = profile.copy(currentXp = profile.currentXp - cost)
                repository.updateProfile(updatedProfile)
                
                val newDueDate = (task.dueDate ?: System.currentTimeMillis()) + 86_400_000L
                val updatedTask = task.copy(dueDate = newDueDate)
                repository.update(updatedTask)
                reminderManager.scheduleReminder(updatedTask)
                
                toastEvents.emit("⏰ Задача отложена на 1 день! Списано 5 XP.")
            } else {
                toastEvents.emit("Недостаточно XP для переноса задачи! Нужно 5 XP.")
            }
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
            val updatedTask = task.copy(isCompleted = true, completedAt = System.currentTimeMillis())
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

            // Schedule-based modifiers (Earlier than due date: +10 XP, Day of due date: normal, Overdue: -20% base task cost/reward)
            var scheduleBonus = 0
            var scheduleFactor = 1.00f
            if (task.dueDate != null) {
                val todayStr = format.format(Date(currentTime))
                val dueStr = format.format(Date(task.dueDate))
                if (todayStr < dueStr) {
                    scheduleBonus = 10
                    toastEvents.emit("🚀 Выполнено раньше срока! Получено на 10 XP больше!")
                } else if (todayStr > dueStr) {
                    scheduleFactor = 0.80f
                    toastEvents.emit("⏳ Выполнено с опозданием. Базовая стоимость снижена на -20%.")
                } else {
                    toastEvents.emit("🎯 Выполнено день в день!")
                }
            }

            val adjustedBaseXp = (baseXp * scheduleFactor).toInt()
            val totalBaseXpToGrant = adjustedBaseXp + sameDayBonus + qualityBonus + scheduleBonus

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

            // Generate completion report for dialog
            val subtaskList = task.getSubtasks()
            val completedSubs = subtaskList.count { it.isDone }
            val totalSubs = subtaskList.size

            val report = TaskCompletionReport(
                taskTitle = task.title,
                completedSubtasks = completedSubs,
                totalSubtasks = totalSubs,
                baseXp = baseXp,
                scheduleFactor = scheduleFactor,
                scheduleBonus = scheduleBonus,
                sameDayBonus = sameDayBonus,
                qualityBonus = qualityBonus,
                seriesMultiplier = seriesMultiplier,
                finalXp = finalXpGranted,
                isFocusMode = completedInFocusMode,
                isDeadline = task.dueDate != null,
                isEisenhower = task.isImportant && task.isUrgent,
                isDeepFocus = currentTime - task.createdAt > 25 * 60 * 1000L,
                streakCount = activeStreakCount
            )
            completionReport.value = report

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
                    isImportant = true,
                    isUrgent = true
                )
                repository.insert(challengeTask)
                repository.updateProfile(
                    profile.copy(currentXp = profile.currentXp - cost)
                )
                toastEvents.emit("🔥 Новый челлендж призван: $randomChallenge!")
            } else {
                toastEvents.emit("Недостаточно XP для призыва челленджа! Нужно 20 XP.")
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
                toastEvents.emit("⚡ Задача повышенна до важной!")
            } else {
                toastEvents.emit("Недостаточно XP для усиления задачи! Нужно 15 XP.")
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
                toastEvents.emit("🌀 Приоритеты ваших активных задач успешно перемешаны!")
            } else {
                toastEvents.emit("Недостаточно XP или нет активных задач!")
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
                toastEvents.emit("📈 Инвестиция $amount XP запущена! Выполните $requiredTasks задач за 24 часа.")
            } else {
                toastEvents.emit("Недостаточно XP или инвестиционный фонд уже активен!")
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

                val message = when {
                    completed >= required -> "🔥 Высокая активность! Вы получили +30% прибыли: вернули $returnedXp XP!"
                    completed >= required / 2 -> "📊 Средняя активность. Вы получили +10% прибыли: вернули $returnedXp XP!"
                    else -> "📉 Низкая активность! Вы понесли убыток -10%: вернули только $returnedXp XP!"
                }
                toastEvents.emit(message)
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
                toastEvents.emit("⚡ Тактическое усиление +20% XP успешно активировано на 24 часа!")
            } else {
                toastEvents.emit("Недостаточно XP для покупки буста! Нужно 50 XP.")
            }
        }
    }

    fun toggleFocusMode() {
        viewModelScope.launch {
            val profile = gamificationProfile.value
            if (profile.focusModeActive) {
                repository.updateProfile(profile.copy(focusModeActive = false))
                toastEvents.emit("🧘 Режим глубокого фокуса отключен.")
            } else {
                val cost = 15
                if (profile.currentXp >= cost) {
                    repository.updateProfile(
                        profile.copy(
                            currentXp = profile.currentXp - cost,
                            focusModeActive = true
                        )
                    )
                    toastEvents.emit("🧘 Режим глубокого фокуса активирован (низкоприоритетные задачи скрыты)!")
                } else {
                    toastEvents.emit("Недостаточно XP для режима фокуса! Нужно 15 XP.")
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
                toastEvents.emit("❄️ Серия дней заморожена! Ваша активность продлена на сегодня.")
            } else {
                toastEvents.emit("Недостаточно XP для заморозки! Нужно 40 XP.")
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
                toastEvents.emit("⏰ Задача безопасно перенесена на 24 часа с сохранением серии!")
            } else {
                toastEvents.emit("Недостаточно XP для переноса с сохранением серии! Нужно 30 XP.")
            }
        }
    }

    // --- Gemini AI Assistant Chat Support ---

    val chatMessages = MutableStateFlow<List<ChatMessage>>(listOf(
        ChatMessage("model", "Привет! Я твой игровой ИИ-наставник. Я могу помочь тебе управлять задачами, создавать расписания, отслеживать твою статистику и прогресс персонажа. Чем могу помочь? 😊")
    ))
    val isAiLoading = MutableStateFlow(false)

    private fun getToolsDefinition(): List<com.example.utils.Tool> {
        return listOf(
            com.example.utils.Tool(
                functionDeclarations = listOf(
                    com.example.utils.FunctionDeclaration(
                        name = "get_all_tasks",
                        description = "Возвращает список всех текущих задач пользователя (включая ID, название, описание, статус выполнения, категорию, уровень приоритета и крайний срок)."
                    ),
                    com.example.utils.FunctionDeclaration(
                        name = "get_profile_info",
                        description = "Возвращает информацию о герое/профиле геймификации: уровень, текущий XP, общий XP, активная тема, страйк дней и суточные счетчики задач."
                    ),
                    com.example.utils.FunctionDeclaration(
                        name = "add_task",
                        description = "Добавляет новую задачу в список дел пользователя.",
                        parameters = buildJsonObject {
                            put("type", "OBJECT")
                            putJsonObject("properties") {
                                putJsonObject("title") {
                                    put("type", "STRING")
                                    put("description", "Название задачи")
                                }
                                putJsonObject("description") {
                                    put("type", "STRING")
                                    put("description", "Описание задачи (необязательно)")
                                }
                                putJsonObject("priority") {
                                    put("type", "STRING")
                                    put("description", "Приоритет: LOW, MEDIUM или HIGH (по умолчанию MEDIUM)")
                                }
                                putJsonObject("category") {
                                    put("type", "STRING")
                                    put("description", "Категория: Личное, Работа, Здоровье, Обучение, Спорт (по умолчанию Личное)")
                                }
                                putJsonObject("dueDateOffsetDays") {
                                    put("type", "INTEGER")
                                    put("description", "Крайний срок в виде смещения в днях от сегодня (0 = сегодня, 1 = завтра, 7 = через неделю)")
                                }
                                putJsonObject("isImportant") {
                                    put("type", "BOOLEAN")
                                    put("description", "Важна ли задача (true/false)")
                                }
                                putJsonObject("isUrgent") {
                                    put("type", "BOOLEAN")
                                    put("description", "Срочна ли задача (true/false)")
                                }
                            }
                            putJsonArray("required") { add("title") }
                        }
                    ),
                    com.example.utils.FunctionDeclaration(
                        name = "complete_task",
                        description = "Отмечает задачу как выполненную или невыполненную.",
                        parameters = buildJsonObject {
                            put("type", "OBJECT")
                            putJsonObject("properties") {
                                putJsonObject("id") {
                                    put("type", "INTEGER")
                                    put("description", "Уникальный ID задачи")
                                }
                                putJsonObject("isCompleted") {
                                    put("type", "BOOLEAN")
                                    put("description", "Статус выполнения задачи (true = выполнена, false = активна)")
                                }
                            }
                            putJsonArray("required") {
                                add("id")
                                add("isCompleted")
                            }
                        }
                    ),
                    com.example.utils.FunctionDeclaration(
                        name = "delete_task",
                        description = "Удаляет задачу с указанным ID из списка.",
                        parameters = buildJsonObject {
                            put("type", "OBJECT")
                            putJsonObject("properties") {
                                putJsonObject("id") {
                                    put("type", "INTEGER")
                                    put("description", "Уникальный ID задачи для удаления")
                                }
                            }
                            putJsonArray("required") { add("id") }
                        }
                    ),
                    com.example.utils.FunctionDeclaration(
                        name = "update_task",
                        description = "Обновляет параметры существующей задачи по её ID.",
                        parameters = buildJsonObject {
                            put("type", "OBJECT")
                            putJsonObject("properties") {
                                putJsonObject("id") {
                                    put("type", "INTEGER")
                                    put("description", "Уникальный ID обновляемой задачи")
                                }
                                putJsonObject("title") {
                                    put("type", "STRING")
                                    put("description", "Новое название задачи")
                                }
                                putJsonObject("description") {
                                    put("type", "STRING")
                                    put("description", "Новое описание")
                                }
                                putJsonObject("priority") {
                                    put("type", "STRING")
                                    put("description", "Новый приоритет (LOW, MEDIUM, HIGH)")
                                }
                                putJsonObject("category") {
                                    put("type", "STRING")
                                    put("description", "Новая категория")
                                }
                                putJsonObject("dueDateOffsetDays") {
                                    put("type", "INTEGER")
                                    put("description", "Новый крайний срок (смещение в днях от сегодня)")
                                }
                                putJsonObject("isImportant") {
                                    put("type", "BOOLEAN")
                                    put("description", "Новый статус важности")
                                }
                                putJsonObject("isUrgent") {
                                    put("type", "BOOLEAN")
                                    put("description", "Новый статус срочности")
                                }
                            }
                            putJsonArray("required") { add("id") }
                        }
                    )
                )
            )
        )
    }

    private suspend fun executeToolLocally(name: String, args: JsonObject): JsonObject {
        return withContext(Dispatchers.IO) {
            try {
                when (name) {
                    "get_all_tasks" -> {
                        val currentTasks = repository.allTasks.first()
                        val jsonArr = buildJsonArray {
                            currentTasks.forEach { task ->
                                addJsonObject {
                                    put("id", task.id)
                                    put("title", task.title)
                                    put("description", task.description)
                                    put("isCompleted", task.isCompleted)
                                    put("priority", task.priority.name)
                                    put("category", task.category)
                                    put("isImportant", task.isImportant)
                                    put("isUrgent", task.isUrgent)
                                    if (task.dueDate != null) {
                                        put("dueDate", SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(task.dueDate)))
                                    }
                                }
                            }
                        }
                        buildJsonObject {
                            put("tasks", jsonArr)
                        }
                    }
                    "get_profile_info" -> {
                        val profile = repository.gamificationProfile.first() ?: GamificationProfile()
                        buildJsonObject {
                            put("level", profile.level)
                            put("currentXp", profile.currentXp)
                            put("totalXp", profile.totalXp)
                            put("activeTheme", profile.activeTheme)
                            put("streakCount", profile.streakCount)
                            put("dailyTaskAddedCount", profile.dailyTaskAddedCount)
                            put("dailyTaskCompletedCount", profile.dailyTaskCompletedCount)
                            put("dailyXpEarned", profile.dailyXpEarned)
                        }
                    }
                    "add_task" -> {
                        val title = args["title"]?.jsonPrimitive?.content ?: "Без названия"
                        val desc = args["description"]?.jsonPrimitive?.content ?: ""
                        val priorityStr = args["priority"]?.jsonPrimitive?.content ?: "MEDIUM"
                        val priority = try { TaskPriority.valueOf(priorityStr.uppercase()) } catch (e: Exception) { TaskPriority.MEDIUM }
                        val category = args["category"]?.jsonPrimitive?.content ?: "Личное"
                        val offsetDays = args["dueDateOffsetDays"]?.jsonPrimitive?.intOrNull
                        val dueDate = if (offsetDays != null) {
                            val cal = Calendar.getInstance()
                            cal.add(Calendar.DAY_OF_YEAR, offsetDays)
                            cal.timeInMillis
                        } else null
                        val isImportant = args["isImportant"]?.jsonPrimitive?.booleanOrNull ?: false
                        val isUrgent = args["isUrgent"]?.jsonPrimitive?.booleanOrNull ?: false

                        withContext(Dispatchers.Main) {
                            addTask(title, desc, priority, category, dueDate, isImportant, isUrgent)
                        }
                        buildJsonObject {
                            put("success", true)
                            put("message", "Задача '$title' успешно создана")
                        }
                    }
                    "complete_task" -> {
                        val id = args["id"]?.jsonPrimitive?.int ?: 0
                        val isCompleted = args["isCompleted"]?.jsonPrimitive?.boolean ?: true
                        val currentTasks = repository.allTasks.first()
                        val task = currentTasks.find { it.id == id }
                        if (task != null) {
                            if (task.isCompleted != isCompleted) {
                                withContext(Dispatchers.Main) {
                                    toggleTaskCompletion(task)
                                }
                            }
                            buildJsonObject {
                                put("success", true)
                                put("message", "Статус выполнения задачи с ID $id изменен на $isCompleted")
                            }
                        } else {
                            buildJsonObject {
                                put("success", false)
                                put("message", "Задача с ID $id не найдена")
                            }
                        }
                    }
                    "delete_task" -> {
                        val id = args["id"]?.jsonPrimitive?.int ?: 0
                        val currentTasks = repository.allTasks.first()
                        val task = currentTasks.find { it.id == id }
                        if (task != null) {
                            withContext(Dispatchers.Main) {
                                deleteTask(task)
                            }
                            buildJsonObject {
                                put("success", true)
                                put("message", "Задача с ID $id успешно удалена")
                            }
                        } else {
                            buildJsonObject {
                                put("success", false)
                                put("message", "Задача с ID $id не найдена")
                            }
                        }
                    }
                    "update_task" -> {
                        val id = args["id"]?.jsonPrimitive?.int ?: 0
                        val currentTasks = repository.allTasks.first()
                        val task = currentTasks.find { it.id == id }
                        if (task != null) {
                            val title = args["title"]?.jsonPrimitive?.content ?: task.title
                            val desc = args["description"]?.jsonPrimitive?.content ?: task.description
                            val priorityStr = args["priority"]?.jsonPrimitive?.content
                            val priorityLevel = if (priorityStr != null) {
                                try { TaskPriority.valueOf(priorityStr.uppercase()).level } catch (e: Exception) { task.priorityLevel }
                            } else task.priorityLevel
                            val category = args["category"]?.jsonPrimitive?.content ?: task.category
                            val offsetDays = args["dueDateOffsetDays"]?.jsonPrimitive?.intOrNull
                            val dueDate = if (offsetDays != null) {
                                val cal = Calendar.getInstance()
                                cal.add(Calendar.DAY_OF_YEAR, offsetDays)
                                cal.timeInMillis
                            } else if (args.containsKey("dueDateOffsetDays")) null else task.dueDate
                            val isImportant = args["isImportant"]?.jsonPrimitive?.booleanOrNull ?: task.isImportant
                            val isUrgent = args["isUrgent"]?.jsonPrimitive?.booleanOrNull ?: task.isUrgent
                            
                            val updated = task.copy(
                                title = title,
                                description = desc,
                                priorityLevel = priorityLevel,
                                category = category,
                                dueDate = dueDate,
                                isImportant = isImportant,
                                isUrgent = isUrgent
                            )
                            withContext(Dispatchers.Main) {
                                updateTask(updated)
                            }
                            buildJsonObject {
                                put("success", true)
                                put("message", "Задача с ID $id успешно обновлена")
                            }
                        } else {
                            buildJsonObject {
                                put("success", false)
                                put("message", "Задача с ID $id не найдена")
                            }
                        }
                    }
                    else -> {
                        buildJsonObject {
                            put("error", "Unknown function $name")
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("TaskViewModel", "Error executing tool locally", e)
                buildJsonObject {
                    put("error", e.localizedMessage ?: "Unknown execution error")
                }
            }
        }
    }

    fun sendAiMessage(userText: String) {
        if (userText.isBlank() || isAiLoading.value) return
        
        viewModelScope.launch {
            isAiLoading.value = true
            
            // Add User Message
            val updatedHistory = chatMessages.value.toMutableList()
            updatedHistory.add(ChatMessage("user", userText))
            chatMessages.value = updatedHistory
            
            try {
                val apiKey = com.example.BuildConfig.GEMINI_API_KEY
                if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
                    updatedHistory.add(ChatMessage("model", "Ошибка: API-ключ Gemini не настроен. Пожалуйста, настройте его в панели Secrets в AI Studio."))
                    chatMessages.value = updatedHistory
                    isAiLoading.value = false
                    return@launch
                }
                
                val userEmailVal = googleUserEmail.value ?: "Guest"
                val userNameVal = googleUserName.value ?: "Пользователь"
                val systemPrompt = "Ты — игровой ИИ-наставник по имени TodoZen. Твой собеседник — авторизованный через Google пользователь: $userNameVal ($userEmailVal). Твоя миссия — помогать пользователю достигать целей, организовывать дела, прокачивать уровень и отслеживать показатели. Ты можешь выполнять действия над задачами напрямую, используя вызовы функций (tools). Если пользователь хочет добавить, удалить, обновить или выполнить задачу, ВСЕГДА используй соответствующий инструмент. Отвечай дружелюбно, на русском языке, в игровом подбадривающем стиле!"
                
                // Keep only last 20 messages to fit token limits elegantly
                val recentMessages = if (chatMessages.value.size > 20) chatMessages.value.takeLast(20) else chatMessages.value
                
                val contents = recentMessages.map { msg ->
                    com.example.utils.Content(
                        role = if (msg.role == "user") "user" else "model",
                        parts = listOf(com.example.utils.Part(text = msg.text))
                    )
                }
                
                val request = com.example.utils.GenerateContentRequest(
                    contents = contents,
                    tools = getToolsDefinition(),
                    systemInstruction = com.example.utils.Content(
                        parts = listOf(com.example.utils.Part(text = systemPrompt))
                    )
                )
                
                val response = com.example.utils.GeminiRetrofitClient.service.generateContent(apiKey, request)
                val candidate = response.candidates?.firstOrNull()
                val responseContent = candidate?.content
                val firstPart = responseContent?.parts?.firstOrNull()
                
                if (firstPart?.functionCall != null) {
                    val call = firstPart.functionCall
                    val funcName = call.name
                    val funcArgs = call.args ?: buildJsonObject {}
                    
                    Log.d("TaskViewModel", "Gemini requested tool execution: $funcName with args $funcArgs")
                    
                    val executionResult = executeToolLocally(funcName, funcArgs)
                    
                    // Build continuation sequence
                    val continuationContents = mutableListOf<com.example.utils.Content>()
                    
                    recentMessages.dropLast(1).forEach { msg ->
                        continuationContents.add(
                            com.example.utils.Content(
                                role = if (msg.role == "user") "user" else "model",
                                parts = listOf(com.example.utils.Part(text = msg.text))
                            )
                        )
                    }
                    
                    continuationContents.add(
                        com.example.utils.Content(
                            role = "user",
                            parts = listOf(com.example.utils.Part(text = userText))
                        )
                    )
                    
                    continuationContents.add(
                        com.example.utils.Content(
                            role = "model",
                            parts = responseContent.parts
                        )
                    )
                    
                    continuationContents.add(
                        com.example.utils.Content(
                            role = "user",
                            parts = listOf(
                                com.example.utils.Part(
                                    functionResponse = com.example.utils.FunctionResponse(
                                        name = funcName,
                                        response = executionResult
                                    )
                                )
                            )
                        )
                    )
                    
                    val finalRequest = com.example.utils.GenerateContentRequest(
                        contents = continuationContents,
                        tools = getToolsDefinition(),
                        systemInstruction = com.example.utils.Content(
                            parts = listOf(com.example.utils.Part(text = systemPrompt))
                        )
                    )
                    
                    val finalResponse = com.example.utils.GeminiRetrofitClient.service.generateContent(apiKey, finalRequest)
                    val finalCandidate = finalResponse.candidates?.firstOrNull()
                    val finalText = finalCandidate?.content?.parts?.firstOrNull()?.text ?: "Готово! Я выполнил действие."
                    
                    val finalHistory = chatMessages.value.toMutableList()
                    finalHistory.add(ChatMessage("model", finalText))
                    chatMessages.value = finalHistory
                } else {
                    val text = firstPart?.text ?: "Я не смог распознать запрос."
                    val finalHistory = chatMessages.value.toMutableList()
                    finalHistory.add(ChatMessage("model", text))
                    chatMessages.value = finalHistory
                }
            } catch (e: retrofit2.HttpException) {
                val errorBody = e.response()?.errorBody()?.string()
                Log.e("TaskViewModel", "HTTP Error in Gemini flow: $errorBody", e)
                val errorMsg = if (!errorBody.isNullOrBlank()) {
                    "Ошибка соединения (HTTP ${e.code()}): $errorBody"
                } else {
                    "Ошибка соединения: ${e.localizedMessage}"
                }
                val finalHistory = chatMessages.value.toMutableList()
                finalHistory.add(ChatMessage("model", errorMsg))
                chatMessages.value = finalHistory
            } catch (e: Exception) {
                Log.e("TaskViewModel", "Error in Gemini flow", e)
                val finalHistory = chatMessages.value.toMutableList()
                finalHistory.add(ChatMessage("model", "Ошибка соединения с ИИ: ${e.localizedMessage}"))
                chatMessages.value = finalHistory
            } finally {
                isAiLoading.value = false
            }
        }
    }

    fun clearChatHistory() {
        chatMessages.value = listOf(
            ChatMessage("model", "История чата очищена. Готов к новым игровым приключениям! Чем могу помочь? 😊")
        )
    }
}

@Serializable
data class ChatMessage(
    val role: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class TaskCompletionReport(
    val taskTitle: String,
    val completedSubtasks: Int,
    val totalSubtasks: Int,
    val baseXp: Int,
    val scheduleFactor: Float,
    val scheduleBonus: Int,
    val sameDayBonus: Int,
    val qualityBonus: Int,
    val seriesMultiplier: Float,
    val finalXp: Int,
    val isFocusMode: Boolean,
    val isDeadline: Boolean,
    val isEisenhower: Boolean,
    val isDeepFocus: Boolean,
    val streakCount: Int
)

data class TaskStats(
    val total: Int = 0,
    val completed: Int = 0,
    val active: Int = 0,
    val uncompletedHighPriority: Int = 0,
    val completionPercentage: Int = 0
)

class TaskViewModelFactory(
    private val context: Context,
    private val repository: TaskRepository,
    private val reminderManager: ReminderManager,
    private val backupManager: com.example.utils.BackupManager
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TaskViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return TaskViewModel(context, repository, reminderManager, backupManager) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
