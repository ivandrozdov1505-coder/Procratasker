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
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.filled.*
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
import androidx.compose.ui.text.style.TextOverflow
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
                    context = applicationContext,
                    repository = repository,
                    reminderManager = com.example.utils.ReminderManager(applicationContext),
                    backupManager = com.example.utils.BackupManager(applicationContext)
                )
            )
            val profileState = viewModel.gamificationProfile.collectAsStateWithLifecycle()
            val activeTheme = profileState.value.activeTheme

            MyApplicationTheme(activeTheme = activeTheme) {
                val isLoggedIn by viewModel.isGoogleLoggedIn.collectAsStateWithLifecycle()
                if (isLoggedIn) {
                    TaskDashboardScreen(viewModel = viewModel)
                } else {
                    GoogleSignInScreen(viewModel = viewModel)
                }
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
    val completionReport by viewModel.completionReport.collectAsStateWithLifecycle()

    // State for Dialogs
    var showAddDialog by remember { mutableStateOf(false) }
    var showAiAssistantDialog by remember { mutableStateOf(false) }
    var taskTemplateForAdd by remember { mutableStateOf<Task?>(null) }
    var taskToEdit by remember { mutableStateOf<Task?>(null) }
    var taskToViewDetailsId by remember { mutableStateOf<Int?>(null) }
    val taskToViewDetails = tasks.find { it.id == taskToViewDetailsId }
    var showSortMenu by remember { mutableStateOf(false) }

    // Active screen navigation tab: 0 = Simple List, 1 = Eisenhower Matrix, 2 = Focus Timer
    var activeTab by remember { mutableStateOf(0) }

    // Premium Color Accent Customization
    var activeAccentColor by remember { mutableStateOf(Color(0xFF2FD091)) } // default Slate Teal Mint
    var isThemeMenuExpanded by remember { mutableStateOf(true) }
    var showStatsBottomSheet by remember { mutableStateOf(false) }

    val themeOptions = remember {
        listOf(
            Triple("Мята", Color(0xFF2FD091), "Зеленый"),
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
        val sdfDay = SimpleDateFormat("EEEE", Locale("ru"))
        val sdfDate = SimpleDateFormat("d MMMM", Locale("ru"))
        val dayOfWeek = sdfDay.format(Date()).replaceFirstChar { it.uppercase() }
        val dateMonth = sdfDate.format(Date()).lowercase()
        "$dayOfWeek, $dateMonth"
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
                            onClick = { showAiAssistantDialog = true },
                            containerColor = Color(0xFF8B5CF6),
                            contentColor = Color.White,
                            shape = CircleShape,
                            modifier = Modifier.testTag("ai_assistant_fab")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "ИИ Ассистент",
                                modifier = Modifier.size(24.dp)
                            )
                        }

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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    // 1. Sleek Header with date on left and mini hero profile on right
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = currentDateStr,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            )
                            IconButton(
                                onClick = { isThemeMenuExpanded = !isThemeMenuExpanded },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Palette,
                                    contentDescription = "Выбор темы",
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val xpRequiredForBar = gamificationProfile.level * 1000 // In reference it is 1000 XP
                            val progress = gamificationProfile.currentXp.toFloat() / xpRequiredForBar.coerceAtLeast(1)
                            
                            val googleUserName by viewModel.googleUserName.collectAsStateWithLifecycle()
                            val googleUserEmail by viewModel.googleUserEmail.collectAsStateWithLifecycle()

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.clickable { activeTab = 3 }
                            ) {
                                Box(
                                    modifier = Modifier.size(42.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // Background circle
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .background(Color.Transparent, CircleShape)
                                            .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), CircleShape)
                                    )
                                    // Progress arc
                                    CircularProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, 
                                        
                                        color = MaterialTheme.colorScheme.primary,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    // Icon inside
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Column {
                                    Text(
                                        text = googleUserName ?: "Герой",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = googleUserEmail ?: "${gamificationProfile.currentXp} / $xpRequiredForBar XP",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(4.dp))

                            IconButton(
                                onClick = { viewModel.logoutFromGoogle() },
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(Color.Red.copy(alpha = 0.1f), CircleShape)
                                    .border(1.dp, Color.Red.copy(alpha = 0.3f), CircleShape)
                                    .testTag("logout_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                    contentDescription = "Выйти из аккаунта Google",
                                    tint = Color.Red,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // 2. Expandable Theme Selection Row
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

                    // 3. Weekly Momentum Section
                    Spacer(modifier = Modifier.height(12.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Недельный ритм",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                )
                                IconButton(
                                    onClick = { isThemeMenuExpanded = !isThemeMenuExpanded },
                                    modifier = Modifier.size(20.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isThemeMenuExpanded) Icons.Default.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Палитра интерфейса",
                                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            val daysOfWeek = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
                            val calendar = java.util.Calendar.getInstance()
                            val currentDayOfWeekIndex = when (calendar.get(java.util.Calendar.DAY_OF_WEEK)) {
                                java.util.Calendar.MONDAY -> 0
                                java.util.Calendar.TUESDAY -> 1
                                java.util.Calendar.WEDNESDAY -> 2
                                java.util.Calendar.THURSDAY -> 3
                                java.util.Calendar.FRIDAY -> 4
                                java.util.Calendar.SATURDAY -> 5
                                java.util.Calendar.SUNDAY -> 6
                                else -> 2 // Default Wednesday
                            }

                            val weekDates = remember {
                                val cal = java.util.Calendar.getInstance()
                                val currentIdx = when (cal.get(java.util.Calendar.DAY_OF_WEEK)) {
                                    java.util.Calendar.MONDAY -> 0
                                    java.util.Calendar.TUESDAY -> 1
                                    java.util.Calendar.WEDNESDAY -> 2
                                    java.util.Calendar.THURSDAY -> 3
                                    java.util.Calendar.FRIDAY -> 4
                                    java.util.Calendar.SATURDAY -> 5
                                    java.util.Calendar.SUNDAY -> 6
                                    else -> 0
                                }
                                cal.add(java.util.Calendar.DAY_OF_YEAR, -currentIdx)
                                (0..6).map { i ->
                                    val tempCal = cal.clone() as java.util.Calendar
                                    tempCal.add(java.util.Calendar.DAY_OF_YEAR, i)
                                    tempCal.get(java.util.Calendar.DAY_OF_MONTH)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                daysOfWeek.forEachIndexed { index, day ->
                                    val isSelectedDay = index == currentDayOfWeekIndex
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = day,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                            color = if (isSelectedDay) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .background(
                                                    color = if (isSelectedDay) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant,
                                                    shape = CircleShape
                                                )
                                                .then(
                                                    if (isSelectedDay) {
                                                        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                                    } else {
                                                        Modifier
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val dateNum = weekDates.getOrNull(index) ?: (index + 1)
                                            Text(
                                                text = "$dateNum",
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (isSelectedDay) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (isSelectedDay) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.8f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. Level Info Card (Уровень X)
                    Spacer(modifier = Modifier.height(12.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Уровень ${gamificationProfile.level}",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-0.5).sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "До следующего уровня",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                
                                Button(
                                    onClick = { activeTab = 3 },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text(
                                        text = "Кабинет Героя",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }

                            val xpRequired = gamificationProfile.level * 1000
                            val xpProgress = (gamificationProfile.currentXp.toFloat() / xpRequired).coerceIn(0f, 1f)
                            val primaryColor = MaterialTheme.colorScheme.primary
                            
                            val surfaceColor = MaterialTheme.colorScheme.surface
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(80.dp)
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokeWidth = 6.dp.toPx()
                                    val radius = (size.minDimension - strokeWidth) / 2
                                    
                                    drawCircle(
                                        color = surfaceColor,
                                        radius = radius,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeWidth)
                                    )
                                    
                                    drawArc(
                                        color = primaryColor,
                                        startAngle = -90f,
                                        sweepAngle = 360f * xpProgress,
                                        useCenter = false,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                                            width = strokeWidth,
                                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                                        )
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Default.EmojiEvents,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "XP",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    // 5. Task Focus Header and Mini Grid Cards
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Фокус задач",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .height(130.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Фокус Дня",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                )
                                
                                val activeHighPriorityTasks = remember(tasks) {
                                    tasks.filter { !it.isCompleted }.sortedByDescending { it.priorityLevel }.take(3)
                                }
                                
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (activeHighPriorityTasks.isEmpty()) {
                                        Text("1. Фокус Дня", style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f))
                                        Text("2. Прогресс задач", style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f))
                                        Text("3. Задайте задачи", style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f))
                                    } else {
                                        activeHighPriorityTasks.forEachIndexed { idx, t ->
                                            Text(
                                                text = "${idx + 1}. ${t.title}",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                            }
                        }

                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .height(130.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Прогресс Задач",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier.align(Alignment.Start)
                                )
                                
                                val progressVal = if (stats.total > 0) stats.completed.toFloat() / stats.total else 0f
                                val surfaceColor = MaterialTheme.colorScheme.surface
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val sw = 4.dp.toPx()
                                        val r = (size.minDimension - sw) / 2
                                        drawCircle(
                                            color = surfaceColor,
                                            radius = r,
                                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = sw)
                                        )
                                        drawArc(
                                            color = activeAccentColor,
                                            startAngle = -90f,
                                            sweepAngle = 360f * progressVal,
                                            useCenter = false,
                                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                                width = sw,
                                                cap = androidx.compose.ui.graphics.StrokeCap.Round
                                            )
                                        )
                                    }
                                }
                                
                                Text(
                                    text = "${stats.completed}/${stats.total} Задач завершено",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                )
                            }
                        }

                        Card(
                            modifier = Modifier
                                .weight(1.1f)
                                .height(130.dp)
                                .clickable {
                                    if (morningQuotes.size > 1) {
                                        currentQuoteIndex = morningQuotes.indices.filter { it != currentQuoteIndex }.random()
                                    }
                                },
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Совет",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Lightbulb,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                
                                Text(
                                    text = morningQuotes[currentQuoteIndex],
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp, lineHeight = 11.sp),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                                
                                Text(
                                    text = "Обновить >",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 8.sp, color = MaterialTheme.colorScheme.primary)
                                )
                            }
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
                            .clip(CircleShape)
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
                                imageVector = Icons.AutoMirrored.Filled.List,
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
                            .clip(CircleShape)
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
                            .clip(CircleShape)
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
                        placeholder = { Text("Все задачи") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Поиск",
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
                                    shape = RoundedCornerShape(24.dp)
                                )
                                .testTag("sort_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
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
                item {
                    androidx.compose.foundation.lazy.LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = tasks,
                            key = { it.id }
                        ) { task ->
                            Box(modifier = Modifier.width(180.dp)) {
                                CompactTaskCard(
                                    task = task,
                                    onToggleComplete = { viewModel.toggleTaskCompletion(task) },
                                    onEdit = { taskToEdit = task },
                                    onDelete = { viewModel.deleteTask(task) },
                                    onUpdateTask = { viewModel.updateTask(it) },
                                    onPostponeTask = { viewModel.postponeTask(it) },
                                    onViewDetails = { taskToViewDetailsId = task.id }
                                )
                            }
                        }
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
                        label = { Text(text = "Все задачи") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            iconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isAllSelected,
                            borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                            selectedBorderColor = Color.Transparent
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
                                selectedContainerColor = cat.color,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary, // Since custom categories may vary, map to standard onPrimary
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                                containerColor = MaterialTheme.colorScheme.surface,
                                labelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                iconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isCatSelected,
                                borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                                selectedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.testTag("category_chip_${cat.name}")
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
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
                            icon = Icons.AutoMirrored.Filled.Reply,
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
                        },
                        onPostponeTask = { viewModel.postponeTask(it) },
                        allTasks = tasks,
                        onViewDetails = { taskToViewDetailsId = task.id }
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

    // Task Completion Celebration & Detail Reward Report Dialog
    completionReport?.let { report ->
        AlertDialog(
            onDismissRequest = { viewModel.clearCompletionReport() },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Celebration,
                        contentDescription = null,
                        tint = activeAccentColor,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "Задача выполнена! 🎉",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Task Name card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = activeAccentColor.copy(alpha = 0.08f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = report.taskTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Отличная работа! Баланс XP успешно пополнен.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                    }

                    // 1. Subtasks completion tracking
                    Column {
                        Text(
                            text = "📊 Прогресс подзадач",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        if (report.totalSubtasks > 0) {
                            val percent = ((report.completedSubtasks.toFloat() / report.totalSubtasks) * 100).toInt()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Выполнено: ${report.completedSubtasks} из ${report.totalSubtasks}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "$percent%",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = activeAccentColor
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { report.completedSubtasks.toFloat() / report.totalSubtasks },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                color = activeAccentColor,
                                trackColor = activeAccentColor.copy(alpha = 0.15f)
                            )
                        } else {
                            Text(
                                text = "У этой задачи не было подзадач.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))

                    // 2. Reward Calculation details
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "🎯 Расчёт награды XP",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        // Base XP
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Базовые XP (по лимиту/приоритету):",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                            Text(
                                text = "${report.baseXp} XP",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }

                        // Schedule Factor (Overdue / -20%)
                        if (report.scheduleFactor != 1.0f) {
                            val percentSign = if (report.scheduleFactor < 1.0f) "-20% (Просрочено)" else "Без штрафа"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Множитель времени сдачи:",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                                Text(
                                    text = percentSign,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (report.scheduleFactor < 1.0f) Color(0xFFEF4444) else activeAccentColor
                                )
                            }
                        }

                        // Schedule Bonus (Early completion: +10 XP)
                        if (report.scheduleBonus > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "🚀 Бонус за досрочное выполнение:",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                                Text(
                                    text = "+${report.scheduleBonus} XP",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = activeAccentColor
                                )
                            }
                        }

                        // Same day completion bonus (+5 XP)
                        if (report.sameDayBonus > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "✨ В день создания задачи:",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                                Text(
                                    text = "+${report.sameDayBonus} XP",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = activeAccentColor
                                )
                            }
                        }

                        // Focus Mode Bonus (+20 XP)
                        if (report.isFocusMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "🧘 Режим глубокого фокуса:",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                                Text(
                                    text = "+20 XP",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = activeAccentColor
                                )
                            }
                        }

                        // Deadline scheduled (+15 XP)
                        if (report.isDeadline) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "📅 Наличие дедлайна:",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                                Text(
                                    text = "+15 XP",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = activeAccentColor
                                )
                            }
                        }

                        // Eisenhower Q1 (+25 XP)
                        if (report.isEisenhower) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "🔥 Квадрант I (Важно и Срочно):",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                                Text(
                                    text = "+25 XP",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = activeAccentColor
                                )
                            }
                        }

                        // Deep focus duration (>25m elapsed) (+30 XP)
                        if (report.isDeepFocus) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "⏳ Качественное время работы (>25 мин):",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                                Text(
                                    text = "+30 XP",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = activeAccentColor
                                )
                            }
                        }

                        // Multiplier Series Streak (+10%, +25%, +50%)
                        if (report.seriesMultiplier > 1.0f) {
                            val streakPercent = when (report.seriesMultiplier) {
                                1.50f -> "+50% за серию (10+ дней)"
                                1.25f -> "+25% за серию (5+ дней)"
                                1.10f -> "+10% за серию (3+ дней)"
                                else -> "+${((report.seriesMultiplier - 1.0f) * 100).toInt()}%"
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "🔥 Множитель за серию дней:",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                                Text(
                                    text = "x${report.seriesMultiplier} ($streakPercent)",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = activeAccentColor
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f))
                        Spacer(modifier = Modifier.height(4.dp))

                        // Total final XP granted
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Итоговые XP:",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "+${report.finalXp} XP",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = activeAccentColor
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.clearCompletionReport() },
                    colors = ButtonDefaults.buttonColors(containerColor = activeAccentColor)
                ) {
                    Text("Отлично!", color = Color.White)
                }
            }
        )
    }

    if (showAiAssistantDialog) {
        GeminiChatDialog(
            viewModel = viewModel,
            onDismiss = { showAiAssistantDialog = false }
        )
    }

    // Modal adding form dialog
    if (showAddDialog || taskTemplateForAdd != null) {
        val template = taskTemplateForAdd
        TaskAddEditDialog(
            task = template,
            allAvailableTasks = tasks,
            onDismiss = {
                showAddDialog = false
                taskTemplateForAdd = null
            },
            onSave = { title, description, priority, category, dueDate, isImportant, isUrgent, subtasks, linkedTaskIds ->
                viewModel.addTask(title, description, priority, category, dueDate, isImportant, isUrgent, subtasks, linkedTaskIds)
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
            allAvailableTasks = tasks,
            onDismiss = { taskToEdit = null },
            onSave = { title, description, priority, category, dueDate, isImportant, isUrgent, subtasks, linkedTaskIds ->
                val updatedTask = currentTask.copy(
                    title = title.trim(),
                    description = description.trim(),
                    priorityLevel = priority.level,
                    category = category,
                    dueDate = dueDate,
                    isImportant = isImportant,
                    isUrgent = isUrgent
                ).withSubtasks(subtasks).withLinkedTasks(linkedTaskIds)
                viewModel.updateTask(updatedTask)
                taskToEdit = null
            }
        )
    }

    // Modal task details viewer dialog
    if (taskToViewDetails != null) {
        val currentTask = taskToViewDetails!!
        com.example.ui.TaskDetailDialog(
            task = currentTask,
            allTasks = tasks,
            onDismiss = { taskToViewDetailsId = null },
            onUpdateTask = { updated ->
                viewModel.updateTask(updated)
            },
            onEdit = {
                taskToEdit = currentTask
            },
            onDelete = {
                viewModel.deleteTask(currentTask)
            },
            onPostponeTask = {
                viewModel.postponeTask(it)
            },
            onDuplicate = {
                viewModel.addTask(currentTask.title, currentTask.description, currentTask.priority, currentTask.category, currentTask.dueDate, currentTask.isImportant, currentTask.isUrgent)
            },
            onNavigateToTask = { targetId ->
                taskToViewDetailsId = targetId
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
        shape = RoundedCornerShape(24.dp)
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
