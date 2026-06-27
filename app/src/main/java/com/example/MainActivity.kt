package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppDatabase
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.BorderStroke
import com.example.data.Task
import com.example.data.TaskRepository
import com.example.ui.*
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.PriorityHigh
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val requestPermissionLauncher = registerForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { isGranted: Boolean ->
                // Handle permission response if necessary
            }
            requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        
        // Initialize Room Database and Repository
        val database = AppDatabase.getDatabase(this)
        val repository = TaskRepository(database.taskDao())

        setContent {
            val viewModel: TaskViewModel = viewModel(
                factory = TaskViewModelFactory(
                    repository = repository,
                    reminderManager = com.example.utils.ReminderManager(applicationContext)
                )
            )
            val profileState = viewModel.gamificationProfile.collectAsStateWithLifecycle()
            val activeTheme = profileState.value.activeTheme

            MyApplicationTheme(activeTheme = activeTheme) {
                TaskDashboardScreen(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDashboardScreen(
    viewModel: TaskViewModel,
    modifier: Modifier = Modifier
) {
    // Collect reactive UI states
    val tasks by viewModel.filteredTasks.collectAsStateWithLifecycle()
    val stats by viewModel.taskStats.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedStatus by viewModel.selectedStatus.collectAsStateWithLifecycle()
    val selectedSort by viewModel.selectedSort.collectAsStateWithLifecycle()
    val gamificationProfile by viewModel.gamificationProfile.collectAsStateWithLifecycle()

    // State for Dialogs
    var showAddDialog by remember { mutableStateOf(false) }
    var taskTemplateForAdd by remember { mutableStateOf<Task?>(null) }
    var taskToEdit by remember { mutableStateOf<Task?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }

    // Active screen navigation tab: 0 = Simple List, 1 = Eisenhower Matrix, 2 = Focus Timer
    var activeTab by remember { mutableStateOf(0) }

    // Premium Color Accent Customization
    var activeAccentColor by remember { mutableStateOf(Color(0xFF10B981)) } // default Eco Emerald Green
    var isThemeMenuExpanded by remember { mutableStateOf(false) }
    var showStatsBottomSheet by remember { mutableStateOf(false) }

    val themeOptions = remember {
        listOf(
            Triple("Мята", Color(0xFF10B981), "Зеленый"),
            Triple("Лаванда", Color(0xFF8B5CF6), "Фиолетовый"),
            Triple("Пламя", Color(0xFFEF4444), "Красный"),
            Triple("Кобальт", Color(0xFF2563EB), "Синий"),
            Triple("Танжерин", Color(0xFFF59E0B), "Оранжевый"),
            Triple("Неон", Color(0xFFD926A9), "Розовый")
        )
    }

    // Dynamic advice/quote at dashboard
    val morningQuotes = remember {
        listOf(
            "«Правило 2 минут: Если дело занимает меньше двух минут — сделайте его немедленно!»",
            "«Сосредоточьтесь на важном, а не на срочном. Матрица Эйзенхауэра поможет вам в этом!»",
            "«Успешные люди планируют свой день с вечера. Запишите задачи прямо сейчас!»",
            "«Каждая минута планирования экономит до СЕМИ минут выполнения.»"
        )
    }
    var currentQuoteIndex by remember { mutableStateOf((morningQuotes.indices).random()) }

    // Date header formatting
    val currentDateStr = remember {
        val sdf = SimpleDateFormat("EEEE, d MMMM", Locale("ru"))
        sdf.format(Date()).replaceFirstChar { it.uppercase() }
    }

    val customColorScheme = MaterialTheme.colorScheme.copy(
        primary = activeAccentColor,
        secondary = activeAccentColor.copy(alpha = 0.8f)
    )

    MaterialTheme(colorScheme = customColorScheme) {
        Scaffold(
            modifier = modifier.fillMaxSize().testTag("dashboard_scaffold"),
            floatingActionButton = {
                // Show floating action button only if we are in Tasks or Matrix tabs
                if (activeTab != 2) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .padding(8.dp)
                            .navigationBarsPadding()
                    ) {
                        FloatingActionButton(
                            onClick = { showAddDialog = true },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = CircleShape,
                            modifier = Modifier.testTag("add_task_fab")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Добавить задачу",
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            },
            floatingActionButtonPosition = FabPosition.End
        ) { innerPadding ->
            // Helper Local Composables to avoid duplicate definition
            val HeaderSection = @Composable {
                // 1. Sleek Header with dynamic date and productivity greetings
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = currentDateStr,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Мои Дела",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.5).sp
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Settings Palette Trigger Icon
                            IconButton(
                                onClick = { isThemeMenuExpanded = !isThemeMenuExpanded },
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Palette,
                                    contentDescription = "Палитра интерфейса",
                                    tint = activeAccentColor
                                )
                            }

                            // Small indicator badge for high priority tasks
                            if (stats.uncompletedHighPriority > 0) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(PriorityHigh.copy(alpha = 0.15f))
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "Срочно: ${stats.uncompletedHighPriority}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                        color = PriorityHigh
                                    )
                                }
                            }
                        }
                    }

                    // Expandable Theme Selection Row
                    if (isThemeMenuExpanded) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Цветовая палитра интерфейса:",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            themeOptions.forEach { opt ->
                                val isSelected = activeAccentColor == opt.second
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) opt.second.copy(alpha = 0.15f) else Color.Transparent)
                                        .clickable { activeAccentColor = opt.second }
                                        .background(
                                            color = if (isSelected) opt.second.copy(alpha = 0.08f) else Color.Transparent,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .background(opt.second, CircleShape)
                                        )
                                        Text(
                                            text = opt.first,
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Gamification: Level and XP Progress (Hero Profile)
                    Spacer(modifier = Modifier.height(16.dp))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activeTab = 3 },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.EmojiEvents,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Уровень ${gamificationProfile.level}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        text = "Кабинет Героя",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            
                            val xpRequired = gamificationProfile.level * 100
                            val xpProgress = (gamificationProfile.currentXp.toFloat() / xpRequired).coerceIn(0f, 1f)
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "До следующего уровня",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${gamificationProfile.currentXp} / $xpRequired XP",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { xpProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                            )
                        }
                    }
                }

                // 2. Linear Progressive Statistic Banner (Click to open analytics)
                TaskStatsBanner(
                    stats = stats,
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .clickable { activeTab = 3 }
                )

                // Time-Of-Day Greeting & Dynamic Tip Row
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = activeAccentColor.copy(alpha = 0.05f)
                    ),
                    border = BorderStroke(1.dp, activeAccentColor.copy(alpha = 0.15f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(activeAccentColor.copy(alpha = 0.12f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lightbulb,
                                contentDescription = null,
                                tint = activeAccentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Совет продуктивности",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = activeAccentColor
                            )
                            Text(
                                text = morningQuotes[currentQuoteIndex],
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                            )
                        }
                        IconButton(
                            onClick = {
                                if (morningQuotes.size > 1) {
                                    currentQuoteIndex = morningQuotes.indices.filter { it != currentQuoteIndex }.random()
                                }
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Обновить совет",
                                tint = activeAccentColor.copy(alpha = 0.6f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            val TabSwitcherSection = @Composable {
                // Custom 3-Tab visual layout switcher (Tasks, Matrix, Pomodoro Focus)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .background(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Tab 1: List View
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (activeTab == 0) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { activeTab = 0 }
                            .padding(vertical = 10.dp)
                            .testTag("tab_list_view"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.List,
                                contentDescription = null,
                                tint = if (activeTab == 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Дела",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (activeTab == 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                            )
                        }
                    }

                    // Tab 2: Eisenhower Matrix View
                    Box(
                        modifier = Modifier
                            .weight(1.3f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (activeTab == 1) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { activeTab = 1 }
                            .padding(vertical = 10.dp)
                            .testTag("tab_matrix_view"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.GridView,
                                contentDescription = null,
                                tint = if (activeTab == 1) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Матрица",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (activeTab == 1) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                            )
                        }
                    }

                    // Tab 3: Pomodoro Focus Timer View!
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (activeTab == 2) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { activeTab = 2 }
                            .padding(vertical = 10.dp)
                            .testTag("tab_focus_view"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = null,
                                tint = if (activeTab == 2) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Фокус",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (activeTab == 2) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }

            if (activeTab == 0) {
                // For Tab 0, render a single LazyColumn for the entire page to allow unified scrolling!
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .testTag("main_task_scroll_pane"),
                    contentPadding = PaddingValues(top = innerPadding.calculateTopPadding(), bottom = 100.dp)
                ) {
                    item {
                        HeaderSection()
                    }
                    item {
                        TabSwitcherSection()
                    }

                    // search & sorting Section
                    item {
                        Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                    // Sleek Search Field
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.searchQuery.value = it },
                        placeholder = { Text("Поиск задач...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search",
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.searchQuery.value = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Очистить поиск",
                                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .testTag("search_text_input"),
                        shape = RoundedCornerShape(28.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        singleLine = true
                    )

                    // Interactive Filter/Sort IconButton
                    Box {
                        IconButton(
                            onClick = { showSortMenu = true },
                            modifier = Modifier
                                .size(52.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .testTag("sort_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sort,
                                contentDescription = "Сортировка",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        // Dropdown menu for picking sort order
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            SortOption.values().forEach { option ->
                                val isSelected = selectedSort == option
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = option.displayName,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        viewModel.selectedSort.value = option
                                        showSortMenu = false
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = when (option) {
                                                SortOption.BY_PRIORITY -> Icons.Default.Flag
                                                SortOption.BY_DATE_CREATED -> Icons.Default.Schedule
                                                SortOption.BY_DUE_DATE -> Icons.Default.CalendarMonth
                                            },
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                        )
                                    },
                                    modifier = Modifier.testTag("sort_option_${option.name}")
                                )
                            }
                        }
                    }
                }
            }

            // 4. Status Chips Row (Все / Активные / Выполненные)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusFilter.values().forEach { filter ->
                        val isSelected = selectedStatus == filter
                        FilterChip(
                            selected = isSelected,
                            onClick = { viewModel.selectedStatus.value = filter },
                            label = { Text(text = filter.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("status_chip_${filter.name}")
                        )
                    }
                }
            }

            // 5. Category scroll list
            item {
                Text(
                    text = "Категории",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    modifier = Modifier.padding(start = 24.dp, top = 12.dp, bottom = 4.dp)
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // "Все" Chip helper
                    val isAllSelected = selectedCategory == "Все"
                    FilterChip(
                        selected = isAllSelected,
                        onClick = { viewModel.selectedCategory.value = "Все" },
                        label = { Text(text = "Все категории") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("category_chip_All")
                    )

                    Categories.forEach { cat ->
                        val isCatSelected = selectedCategory == cat.name
                        FilterChip(
                            selected = isCatSelected,
                            onClick = { viewModel.selectedCategory.value = cat.name },
                            label = { Text(text = cat.name) },
                            leadingIcon = {
                                Icon(imageVector = cat.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = cat.color.copy(alpha = 0.2f),
                                selectedLabelColor = cat.color,
                                selectedLeadingIconColor = cat.color
                            ),
                            modifier = Modifier.testTag("category_chip_${cat.name}")
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
            }

            // 6. Dynamic Scrollable Listing of Task objects with animated states
            if (tasks.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            // Polished empty state graphical layout
                            Box(
                                modifier = Modifier
                                    .size(96.dp)
                                    .background(
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (searchQuery.isNotBlank()) Icons.Default.Search else Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(48.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                            Text(
                                text = if (searchQuery.isNotBlank()) "Задачи не найдены" else "Ваш список пуст",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (searchQuery.isNotBlank()) {
                                    "Попробуйте изменить поисковый запрос"
                                } else {
                                    "Нажмите кнопку (+) снизу, чтобы добавить первую задачу"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 32.dp)
                            )
                        }
                    }
                }
            } else {
                items(
                    items = tasks,
                    key = { it.id },
                    contentType = { "taskCard" }
                ) { task ->
                    SwipeToDismissTaskCard(
                        task = task,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        onToggleComplete = { viewModel.toggleTaskCompletion(task) },
                        onEdit = { taskToEdit = task },
                        onDelete = { viewModel.deleteTask(task) },
                        onDuplicate = {
                            viewModel.addTask(task.title, task.description, task.priority, task.category, task.dueDate, task.isImportant, task.isUrgent)
                        },
                        onUpdateTask = { updated ->
                            viewModel.updateTask(updated)
                        }
                    )
                }
            }
        }
    } else if (activeTab == 1) {
        // Section 2: Eisenhower Matrix view inside a single scrolling LazyColumn!
        var selectedQuadrant by remember { mutableStateOf(1) } // 1..4

        // Categorized tasks lists
        val (q1Tasks, q2Tasks, q3Tasks, q4Tasks) = remember(tasks) {
            listOf(
                tasks.filter { it.isImportant && it.isUrgent },
                tasks.filter { it.isImportant && !it.isUrgent },
                tasks.filter { !it.isImportant && it.isUrgent },
                tasks.filter { !it.isImportant && !it.isUrgent }
            )
        }

        val (q1ActiveCount, q2ActiveCount, q3ActiveCount, q4ActiveCount) = remember(q1Tasks, q2Tasks, q3Tasks, q4Tasks) {
            listOf(
                q1Tasks.count { !it.isCompleted },
                q2Tasks.count { !it.isCompleted },
                q3Tasks.count { !it.isCompleted },
                q4Tasks.count { !it.isCompleted }
            )
        }

        val activeQuadrantInfo = remember(selectedQuadrant, q1Tasks, q2Tasks, q3Tasks, q4Tasks) {
            when (selectedQuadrant) {
                1 -> QuadrantDetails(
                    title = "🎯 Важно и Срочно (Сделать сейчас)",
                    subtitle = "Концентрированные дела, требующие незамедлительного внимания.",
                    color = Color(0xFFEF4444),
                    isImportant = true,
                    isUrgent = true,
                    tasksList = q1Tasks
                )
                2 -> QuadrantDetails(
                    title = "📅 Важно, но Не срочно (Запланировать)",
                    subtitle = "Стратегические цели и планы без горящих сроков. Запланируйте время.",
                    color = Color(0xFF10B981),
                    isImportant = true,
                    isUrgent = false,
                    tasksList = q2Tasks
                )
                3 -> QuadrantDetails(
                    title = "👥 Неважно, но Срочно (Делегировать)",
                    subtitle = "Мелкие задачи и запросы. Передайте коллегам или автоматизируйте.",
                    color = Color(0xFFF59E0B),
                    isImportant = false,
                    isUrgent = true,
                    tasksList = q3Tasks
                )
                else -> QuadrantDetails(
                    title = "🗑️ Неважно и Не срочно (Отложить / Удалить)",
                    subtitle = "Внешние раздражители или пассивные поглотители времени.",
                    color = Color(0xFF64748B),
                    isImportant = false,
                    isUrgent = false,
                    tasksList = q4Tasks
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .testTag("matrix_scroll_pane"),
            contentPadding = PaddingValues(top = innerPadding.calculateTopPadding(), bottom = 100.dp)
        ) {
            item {
                HeaderSection()
            }
            item {
                TabSwitcherSection()
            }
            item {
                Text(
                    text = "Распределяйте задачи по срочности и важности для эффективного планирования.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                    textAlign = TextAlign.Center
                )
            }

            item {
                // Beautiful interactive 2x2 grid representing the Eisenhower Matrix quadrants
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Row 1: Q1 (Do) & Q2 (Decide)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuadrantSelectionCard(
                            title = "Сделать сейчас",
                            subtitle = "Важно и Срочно",
                            count = q1ActiveCount,
                            color = Color(0xFFEF4444), // Crimson/Red
                            isSelected = selectedQuadrant == 1,
                            onClick = { selectedQuadrant = 1 },
                            icon = Icons.Default.Bolt,
                            modifier = Modifier.weight(1f).testTag("matrix_quadrant_1")
                        )

                        QuadrantSelectionCard(
                            title = "Запланировать",
                            subtitle = "Важно, не Срочно",
                            count = q2ActiveCount,
                            color = Color(0xFF10B981), // Emerald/Primary Green
                            isSelected = selectedQuadrant == 2,
                            onClick = { selectedQuadrant = 2 },
                            icon = Icons.Default.CalendarMonth,
                            modifier = Modifier.weight(1f).testTag("matrix_quadrant_2")
                        )
                    }

                    // Row 2: Q3 (Delegate) & Q4 (Eliminate)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuadrantSelectionCard(
                            title = "Делегировать",
                            subtitle = "Неважно, Срочно",
                            count = q3ActiveCount,
                            color = Color(0xFFF59E0B), // Amber/Orange
                            isSelected = selectedQuadrant == 3,
                            onClick = { selectedQuadrant = 3 },
                            icon = Icons.Default.Reply,
                            modifier = Modifier.weight(1f).testTag("matrix_quadrant_3")
                        )

                        QuadrantSelectionCard(
                            title = "Минимизировать",
                            subtitle = "Неважно, Несрочно",
                            count = q4ActiveCount,
                            color = Color(0xFF64748B), // Slate/Gray
                            isSelected = selectedQuadrant == 4,
                            onClick = { selectedQuadrant = 4 },
                            icon = Icons.Default.DeleteSweep,
                            modifier = Modifier.weight(1f).testTag("matrix_quadrant_4")
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeQuadrantInfo.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = activeQuadrantInfo.color
                        )
                        Text(
                            text = activeQuadrantInfo.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                        )
                    }

                    // Small quick icon to add task matching exactly these attributes right into this Quadrant
                    IconButton(
                        onClick = {
                            taskTemplateForAdd = Task(
                                id = 0,
                                title = "",
                                isImportant = activeQuadrantInfo.isImportant,
                                isUrgent = activeQuadrantInfo.isUrgent
                            )
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .background(
                                color = activeQuadrantInfo.color.copy(alpha = 0.15f),
                                shape = CircleShape
                            )
                            .testTag("add_task_to_quadrant")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Добавить в квадрант",
                            tint = activeQuadrantInfo.color,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
            }

            // Scrollable Quadrant content listing
            if (activeQuadrantInfo.tasksList.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .background(
                                        color = activeQuadrantInfo.color.copy(alpha = 0.08f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = activeQuadrantInfo.color.copy(alpha = 0.6f),
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Отличная работа!",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "В этой категории нет невыполненных дел.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(
                    items = activeQuadrantInfo.tasksList,
                    key = { it.id }
                ) { task ->
                    SwipeToDismissTaskCard(
                        task = task,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        onToggleComplete = { viewModel.toggleTaskCompletion(task) },
                        onEdit = { taskToEdit = task },
                        onDelete = { viewModel.deleteTask(task) },
                        onDuplicate = {
                            viewModel.addTask(task.title, task.description, task.priority, task.category, task.dueDate, task.isImportant, task.isUrgent)
                        },
                        onUpdateTask = { updated ->
                            viewModel.updateTask(updated)
                        }
                    )
                }
            }
        }
    } else if (activeTab == 2) {
        // Tab 2: Pomodoro Focus Timer screen inside a single scrolling Column to allow outer layout unified scrolling!
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(top = innerPadding.calculateTopPadding(), bottom = 100.dp)
                .consumeWindowInsets(innerPadding)
        ) {
            HeaderSection()
            TabSwitcherSection()
            FocusTimerScreen(
                tasks = tasks,
                onToggleTaskComplete = { task -> viewModel.toggleTaskCompletion(task, completedInFocusMode = true) },
                modifier = Modifier.fillMaxWidth(),
                isScrollable = false
            )
        }
    } else if (activeTab == 3) {
        com.example.ui.AdvancedAnalyticsScreen(
            tasks = tasks,
            stats = stats,
            profile = gamificationProfile,
            viewModel = viewModel,
            onBack = { activeTab = 0 }
        )
    }

    // Modal adding form dialog
    if (showAddDialog || taskTemplateForAdd != null) {
        val template = taskTemplateForAdd
        TaskAddEditDialog(
            task = template,
            onDismiss = {
                showAddDialog = false
                taskTemplateForAdd = null
            },
            onSave = { title, description, priority, category, dueDate, isImportant, isUrgent ->
                viewModel.addTask(title, description, priority, category, dueDate, isImportant, isUrgent)
                showAddDialog = false
                taskTemplateForAdd = null
            }
        )
    }

    // Modal editing form dialog
    if (taskToEdit != null) {
        val currentTask = taskToEdit!!
        TaskAddEditDialog(
            task = currentTask,
            onDismiss = { taskToEdit = null },
            onSave = { title, description, priority, category, dueDate, isImportant, isUrgent ->
                val updatedTask = currentTask.copy(
                    title = title.trim(),
                    description = description.trim(),
                    priorityLevel = priority.level,
                    category = category,
                    dueDate = dueDate,
                    isImportant = isImportant,
                    isUrgent = isUrgent
                )
                viewModel.updateTask(updatedTask)
                taskToEdit = null
            }
        )
    }

    // High fidelity diagnostics/progress bottom sheet dialog details report
    if (showStatsBottomSheet) {
        val (q1Count, q2Count, q3Count, q4Count) = remember(tasks) {
            listOf(
                tasks.count { it.isImportant && it.isUrgent },
                tasks.count { it.isImportant && !it.isUrgent },
                tasks.count { !it.isImportant && it.isUrgent },
                tasks.count { !it.isImportant && !it.isUrgent }
            )
        }
        
        val (q1Done, q2Done, q3Done, q4Done) = remember(tasks) {
            listOf(
                tasks.count { it.isImportant && it.isUrgent && it.isCompleted },
                tasks.count { it.isImportant && !it.isUrgent && it.isCompleted },
                tasks.count { !it.isImportant && it.isUrgent && it.isCompleted },
                tasks.count { !it.isImportant && !it.isUrgent && it.isCompleted }
            )
        }

        val completedCount = stats.completed
        val userRank = when {
            completedCount == 0 -> "Новичок планирования 🧭"
            completedCount in 1..4 -> "Активист Эйзенхауэра 📈"
            completedCount in 5..9 -> "Мастер продуктивности ⚡"
            else -> "Гуру эффективности 👑"
        }

        AlertDialog(
            onDismissRequest = { showStatsBottomSheet = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(imageVector = Icons.Default.Analytics, contentDescription = null, tint = activeAccentColor)
                    Text("Аналитика продуктивности", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Rank badge card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = activeAccentColor.copy(alpha = 0.1f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Ваш статус:", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text(userRank, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = activeAccentColor)
                        }
                    }

                    Text("Распределение по квадрантам Эйзенхауэра:", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))

                    // Q1 statistics indicator
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("I: Сделать сейчас (Важно & Срочно)", style = MaterialTheme.typography.bodySmall)
                            Text("$q1Done из $q1Count выполнены", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold))
                        }
                        LinearProgressIndicator(
                            progress = { if (q1Count > 0) q1Done.toFloat() / q1Count else 0f },
                            modifier = Modifier.fillMaxWidth().height(6.dp).padding(top = 4.dp).clip(CircleShape),
                            color = Color(0xFFEF4444),
                            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)
                        )
                    }

                    // Q2 statistics indicator
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("II: Запланировать (Важно & Не срочно)", style = MaterialTheme.typography.bodySmall)
                            Text("$q2Done из $q2Count выполнены", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold))
                        }
                        LinearProgressIndicator(
                            progress = { if (q2Count > 0) q2Done.toFloat() / q2Count else 0f },
                            modifier = Modifier.fillMaxWidth().height(6.dp).padding(top = 4.dp).clip(CircleShape),
                            color = Color(0xFF10B981),
                            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)
                        )
                    }

                    // Q3 statistics indicator
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("III: Делегировать (Неважно & Срочно)", style = MaterialTheme.typography.bodySmall)
                            Text("$q3Done из $q3Count выполнены", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold))
                        }
                        LinearProgressIndicator(
                            progress = { if (q3Count > 0) q3Done.toFloat() / q3Count else 0f },
                            modifier = Modifier.fillMaxWidth().height(6.dp).padding(top = 4.dp).clip(CircleShape),
                            color = Color(0xFFF59E0B),
                            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)
                        )
                    }

                    // Q4 statistics indicator
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("IV: Минимизировать (Неважно & Не срочно)", style = MaterialTheme.typography.bodySmall)
                            Text("$q4Done из $q4Count выполнены", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold))
                        }
                        LinearProgressIndicator(
                            progress = { if (q4Count > 0) q4Done.toFloat() / q4Count else 0f },
                            modifier = Modifier.fillMaxWidth().height(6.dp).padding(top = 4.dp).clip(CircleShape),
                            color = Color(0xFF64748B),
                            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStatsBottomSheet = false }) {
                    Text("Отлично", color = activeAccentColor)
                }
            }
        )
    }

    var activeXpAnimAmount by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.xpGainedEvents.collect { amount ->
            activeXpAnimAmount = amount
        }
    }

    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collect { message ->
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
        }
    }

    activeXpAnimAmount?.let { amount ->
        com.example.ui.XpAnimationOverlay(
            xpAmount = amount,
            profile = gamificationProfile,
            onDismiss = { activeXpAnimAmount = null }
        )
    }

    var showConfetti by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.confettiEvents.collect {
            showConfetti = true
        }
    }

    if (showConfetti) {
        com.example.ui.ConfettiOverlay(
            onDismiss = { showConfetti = false }
        )
    }
}
}
}

@Composable
fun QuadrantSelectionCard(
    title: String,
    subtitle: String,
    count: Int,
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.height(100.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) color.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) color else MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(
                            color = color.copy(alpha = if (isSelected) 0.25f else 0.1f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(16.dp)
                    )
                }

                // Task count badge
                Box(
                    modifier = Modifier
                        .background(
                            color = if (count > 0) color else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (count > 0) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                }
            }

            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                    color = if (isSelected) color else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    maxLines = 1
                )
            }
        }
    }
}

data class QuadrantDetails(
    val title: String,
    val subtitle: String,
    val color: Color,
    val isImportant: Boolean,
    val isUrgent: Boolean,
    val tasksList: List<Task>
)
