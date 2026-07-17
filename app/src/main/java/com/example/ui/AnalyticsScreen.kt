package com.example.ui

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Task
import com.example.data.TaskPriority
import com.example.data.GamificationProfile
import java.util.*
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedAnalyticsScreen(
    tasks: List<Task>,
    stats: TaskStats,
    profile: GamificationProfile,
    viewModel: TaskViewModel,
    onBack: () -> Unit
) {
    var subTabSelected by remember { mutableStateOf(0) } // 0 = Stats, 1 = Themes, 2 = Chaos/Boosts, 3 = Investment
    
    val xpRequiredForNextLevel = profile.level * 100
    val xpProgress = profile.currentXp.toFloat() / xpRequiredForNextLevel
    
    // Level Title calculation
    val heroTitle = when {
        profile.level >= 11 -> "Легенда Эффективности 👑"
        profile.level >= 6 -> "Магистр Тайм-менеджмента 🧙‍♂️"
        profile.level >= 3 -> "Капитан Фокуса 🧑‍✈️"
        else -> "Адепт Продуктивности 🛡️"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Safe drawing top bar
        Spacer(modifier = Modifier.statusBarsPadding())

        // Header: Back Button and RPG Title
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = MaterialTheme.colorScheme.primary)
            }
            Text(
                "Кабинет Героя",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                modifier = Modifier.padding(start = 12.dp),
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // RPG Hero Profile Banner Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
        ) {
            Column(
                modifier = Modifier.padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(52.dp),
                            shadowElevation = 4.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${profile.level}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = heroTitle,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Уровень ${profile.level}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                            )
                        }
                    }

                    // Active Boost Fire indicator
                    if (profile.isBoostActive()) {
                        Surface(
                            color = Color(0xFFF59E0B).copy(alpha = 0.15f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    "+20% XP",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFFF59E0B)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // XP Progress Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Прогресс опыта (XP)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "${profile.currentXp} / $xpRequiredForNextLevel XP",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(xpProgress)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.secondary
                                    )
                                ),
                                CircleShape
                            )
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Quick stats row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Всего накоплено: ${profile.totalXp} XP 💎",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Серия задач: ${profile.streakCount} 🔥",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Sub-Navigation Tabs inside Room Cabinet
        ScrollableTabRow(
            selectedTabIndex = subTabSelected,
            edgePadding = 16.dp,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[subTabSelected]),
                    color = MaterialTheme.colorScheme.primary
                )
            },
            divider = {}
        ) {
            Tab(
                selected = subTabSelected == 0,
                onClick = { subTabSelected = 0 },
                text = { Text("Аналитика", fontWeight = FontWeight.Bold) }
            )
            Tab(
                selected = subTabSelected == 1,
                onClick = { subTabSelected = 1 },
                text = { Text("Темы оформления", fontWeight = FontWeight.Bold) }
            )
            Tab(
                selected = subTabSelected == 2,
                onClick = { subTabSelected = 2 },
                text = { Text("Хаос и Бусты", fontWeight = FontWeight.Bold) }
            )
            Tab(
                selected = subTabSelected == 3,
                onClick = { subTabSelected = 3 },
                text = { Text("Инвест-Фонд", fontWeight = FontWeight.Bold) }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Dynamic Tab Content
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (subTabSelected) {
                0 -> StatsTabContent(tasks, stats, profile, onResetAllData = { viewModel.resetAllData() })
                1 -> ThemesTabContent(profile, viewModel)
                2 -> ChaosAndBoostsTabContent(tasks, profile, viewModel)
                3 -> InvestmentTabContent(profile, viewModel)
            }
        }
    }
}

// ======================== SUB TAB 0: ANALYTICS & STATS ========================

@Composable
fun StatsTabContent(
    tasks: List<Task>,
    stats: TaskStats,
    profile: GamificationProfile,
    onResetAllData: () -> Unit
) {
    val totalTimeSavedStr = "${stats.completed * 25} мин"
    val levelTier = (stats.completed / 5) + 1

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Quad Stats Cards Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MiniStatCard(
                title = "Выполнено",
                value = "${stats.completed}",
                icon = Icons.Default.CheckCircle,
                color = Color(0xFF10B981),
                modifier = Modifier.weight(1f)
            )
            MiniStatCard(
                title = "Сэкономлено",
                value = totalTimeSavedStr,
                icon = Icons.Default.Timer,
                color = Color(0xFF3B82F6),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MiniStatCard(
                title = "Множитель",
                value = if (profile.isBoostActive()) "1.2x ⚡" else "1.0x",
                icon = Icons.Default.ElectricBolt,
                color = Color(0xFFEC4899),
                modifier = Modifier.weight(1f)
            )
            MiniStatCard(
                title = "Ранг Лиги",
                value = "#$levelTier",
                icon = Icons.Default.EmojiEvents,
                color = Color(0xFF8B5CF6),
                modifier = Modifier.weight(1f)
            )
        }

        // Gorgeous line chart of productivity
        Card(
            modifier = Modifier.fillMaxWidth().height(260.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Производительность (7 дней)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                
                val primaryColor = MaterialTheme.colorScheme.primary
                val outlineColor = MaterialTheme.colorScheme.outline
                val surfaceColor = MaterialTheme.colorScheme.surface
                
                // Real stats tracking historical completions
                val points = remember(tasks) {
                    val dailyCompletedCounts = FloatArray(7) { 0f }
                    val dayStartTimes = LongArray(7)
                    val dayEndTimes = LongArray(7)

                    for (i in 0..6) {
                        val cal = Calendar.getInstance()
                        cal.add(Calendar.DAY_OF_YEAR, - (6 - i))
                        
                        cal.set(Calendar.HOUR_OF_DAY, 0)
                        cal.set(Calendar.MINUTE, 0)
                        cal.set(Calendar.SECOND, 0)
                        cal.set(Calendar.MILLISECOND, 0)
                        dayStartTimes[i] = cal.timeInMillis
                        
                        cal.set(Calendar.HOUR_OF_DAY, 23)
                        cal.set(Calendar.MINUTE, 59)
                        cal.set(Calendar.SECOND, 59)
                        cal.set(Calendar.MILLISECOND, 999)
                        dayEndTimes[i] = cal.timeInMillis
                    }

                    tasks.filter { it.isCompleted }.forEach { task ->
                        val compTime = task.completedAt ?: task.createdAt
                        for (i in 0..6) {
                            if (compTime in dayStartTimes[i]..dayEndTimes[i]) {
                                dailyCompletedCounts[i] += 1f
                                break
                            }
                        }
                    }
                    dailyCompletedCounts.toList()
                }

                val dayLabels = remember {
                    val labels = mutableListOf<String>()
                    val sdf = java.text.SimpleDateFormat("EE", java.util.Locale("ru"))
                    for (i in 0..6) {
                        val cal = Calendar.getInstance()
                        cal.add(Calendar.DAY_OF_YEAR, - (6 - i))
                        labels.add(sdf.format(cal.time).replaceFirstChar { it.uppercase() })
                    }
                    labels
                }
                
                Canvas(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val maxPoint = max(1f, points.maxOrNull() ?: 1f)
                    val verticalPadding = 12.dp.toPx()
                    val chartHeight = size.height - 2 * verticalPadding
                    val stepX = size.width / (points.size - 1)
                    val stepY = chartHeight / maxPoint

                    // Draw subtle grid lines (0%, 33%, 66%, 100%)
                    for (i in 0..3) {
                        val y = verticalPadding + chartHeight * (i / 3f)
                        drawLine(
                            color = outlineColor.copy(alpha = 0.15f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    // Compute path line
                    val path = Path()
                    points.forEachIndexed { index, point ->
                        val x = index * stepX
                        val y = size.height - verticalPadding - (point * stepY)
                        if (index == 0) {
                            path.moveTo(x, y)
                        } else {
                            val prevX = (index - 1) * stepX
                            val prevY = size.height - verticalPadding - (points[index - 1] * stepY)
                            val cx = (prevX + x) / 2
                            path.cubicTo(cx, prevY, cx, y, x, y)
                        }
                    }

                    drawPath(
                        path = path,
                        color = primaryColor,
                        style = Stroke(width = 3.5.dp.toPx())
                    )

                    // Mark nodes with customized bullets
                    points.forEachIndexed { index, point ->
                        val x = index * stepX
                        val y = size.height - verticalPadding - (point * stepY)
                        drawCircle(
                            color = surfaceColor,
                            radius = 5.dp.toPx(),
                            center = Offset(x, y)
                        )
                        drawCircle(
                            color = primaryColor,
                            radius = 3.dp.toPx(),
                            center = Offset(x, y)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    dayLabels.forEachIndexed { index, label ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(36.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "${points[index].toInt()}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 9.sp),
                                color = if (points[index] > 0f) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // Category distribution progress bars
        Card(
            modifier = Modifier.fillMaxWidth().wrapContentHeight(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Распределение по категориям",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))

                val catGroups = tasks.groupBy { it.category }
                val maxCatSize = max(1, catGroups.maxOfOrNull { it.value.size } ?: 1)

                if (catGroups.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Нет данных по категориям", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                    }
                } else {
                    catGroups.forEach { (categoryName, catTasks) ->
                        val sizeCount = catTasks.size
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                categoryName,
                                modifier = Modifier.width(90.dp),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(10.dp)
                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), RoundedCornerShape(5.dp))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(sizeCount.toFloat() / maxCatSize)
                                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(5.dp))
                                )
                            }
                            Text(
                                "$sizeCount",
                                modifier = Modifier.width(30.dp).padding(start = 8.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // System Settings & Full Reset section
        var showResetConfirm by remember { mutableStateOf(false) }

        Card(
            modifier = Modifier.fillMaxWidth().wrapContentHeight(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.15f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Text(
                        "Управление данными",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Вы можете полностью сбросить все ваши сохраненные задачи, категории, достижения и уровни. Это действие необратимо.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = { showResetConfirm = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.DeleteForever, contentDescription = null)
                        Text("Полный сброс приложения", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (showResetConfirm) {
            AlertDialog(
                onDismissRequest = { showResetConfirm = false },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text("Подтвердите сброс", fontWeight = FontWeight.Bold)
                    }
                },
                text = {
                    Text("Вы действительно хотите полностью стереть все задачи и обнулить уровень вашего героя? Это удалит также и резервные копии.")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showResetConfirm = false
                            onResetAllData()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Да, удалить всё", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showResetConfirm = false }) {
                        Text("Отмена")
                    }
                }
            )
        }
        
        Spacer(modifier = Modifier.height(40.dp))
    }
}

// ======================== SUB TAB 1: THEMES SHOP ========================

data class CosmeticTheme(
    val id: String,
    val name: String,
    val description: String,
    val cost: Int,
    val primaryColor: Color,
    val secondaryColor: Color,
    val bgPreviewColor: Color
)

@Composable
fun ThemesTabContent(
    profile: GamificationProfile,
    viewModel: TaskViewModel
) {
    val shopThemes = listOf(
        CosmeticTheme("default", "Изумрудный Сад", "Стандартная свежая изумрудная тема.", 0, Color(0xFF10B981), Color(0xFF059669), Color(0xFF0F172A)),
        CosmeticTheme("space_cyber", "Космический Неон", "Неоново-фиолетовый киберпанк для глубокого фокуса.", 250, Color(0xFF8B5CF6), Color(0xFF06B6D4), Color(0xFF090A15)),
        CosmeticTheme("crimson_vamp", "Малиновый Закат", "Таинственный вампирский багряный колорит.", 400, Color(0xFFE11D48), Color(0xFFFDA4AF), Color(0xFF0A0204)),
        CosmeticTheme("forest_zen", "Лесной Дзен", "Природные глубокие оттенки лесного мха и бамбука.", 600, Color(0xFF22C55E), Color(0xFF86EFAC), Color(0xFF050906)),
        CosmeticTheme("gold_emperor", "Королевское Золото", "Роскошный позолоченный стиль для императоров времени.", 1000, Color(0xFFF59E0B), Color(0xFFD97706), Color(0xFF090704))
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Ваш кошелёк: ${profile.currentXp} XP 💎",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(vertical = 4.dp)
        )

        shopThemes.forEach { theme ->
            val isUnlocked = profile.isThemeUnlocked(theme.id)
            val isActive = profile.activeTheme == theme.id

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) 
                                     else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                ),
                border = if (isActive) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Preview palette circles
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(theme.bgPreviewColor)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(color = theme.primaryColor, radius = 10.dp.toPx(), center = Offset(18.dp.toPx(), 26.dp.toPx()))
                            drawCircle(color = theme.secondaryColor, radius = 7.dp.toPx(), center = Offset(34.dp.toPx(), 26.dp.toPx()))
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = theme.name,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = theme.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Action buttons
                    when {
                        isActive -> {
                            Button(
                                onClick = {},
                                enabled = false,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                            ) {
                                Text("Активна", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        isUnlocked -> {
                            OutlinedButton(
                                onClick = { viewModel.selectTheme(theme.id) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Выбрать", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        else -> {
                            Button(
                                onClick = { viewModel.purchaseTheme(theme.id, theme.cost) },
                                enabled = profile.currentXp >= theme.cost,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("${theme.cost} XP", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(40.dp))
    }
}

// ======================== SUB TAB 2: CHAOS & BOOSTS ========================

@Composable
fun ChaosAndBoostsTabContent(
    tasks: List<Task>,
    profile: GamificationProfile,
    viewModel: TaskViewModel
) {
    var slotResult by remember { mutableStateOf<String?>(null) }
    var isSpinning by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Призовите хаос или усильте систему:",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onBackground
        )

        // Slot Machine Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.tertiary)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "🎰 Слот-машина XP",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Испытай удачу! 20 XP за спин.\nПризы: x0.8, x1.5, x3, и ДЖЕКПОТ!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Result display
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = slotResult ?: "Крутите барабан!",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        isSpinning = true
                        slotResult = "Крутим барабан... 🎲"
                        viewModel.playSlotMachine { winnings, message ->
                            slotResult = if (winnings > 0) "+$winnings XP\n$message" else message
                            isSpinning = false
                        }
                    },
                    enabled = profile.currentXp >= 20 && !isSpinning,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                ) {
                    Text(
                        text = "Крутить (20 XP)",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        // Item 1: Challenge of Chaos
        BoostItemRow(
            title = "🎲 Призвать Случайный Челлендж",
            description = "Создает в списке случайную полезную мини-задачу. Стоимость: 20 XP",
            costStr = "20 XP",
            enabled = profile.currentXp >= 20,
            onAction = { viewModel.buyRandomChaosTask() }
        )

        // Item 2: Shuffle Priorities
        val activeTasks = remember(tasks) { tasks.filter { !it.isCompleted } }
        BoostItemRow(
            title = "🌀 Перемешать Приоритеты Дня",
            description = "Равномерно меняет приоритеты ваших текущих задач для новизны. Стоимость: 10 XP",
            costStr = "10 XP",
            enabled = profile.currentXp >= 10 && activeTasks.isNotEmpty(),
            onAction = { viewModel.shuffleAllPriorities(activeTasks) }
        )

        // Item 3: Tactical Boost +20%
        val isBoostActive = profile.isBoostActive()
        BoostItemRow(
            title = "⚡ Тактическое Усиление (+20% XP)",
            description = "Включает буст опыта на 24 часа. Спешите делать великие дела! Стоимость: 50 XP",
            costStr = if (isBoostActive) "АКТИВЕН" else "50 XP",
            enabled = profile.currentXp >= 50 && !isBoostActive,
            onAction = { viewModel.buyXpBoost() }
        )

        // Item 4: Deep Focus Mode
        val isFocusActive = profile.focusModeActive
        BoostItemRow(
            title = "🧘 Режим Глубокого Фокуса",
            description = "Скрывает из списков все низкоприоритетные задачи. Активация: 15 XP. Переключение бесплатно.",
            costStr = if (isFocusActive) "ВКЛЮЧЕН" else "15 XP",
            enabled = isFocusActive || profile.currentXp >= 15,
            onAction = { viewModel.toggleFocusMode() }
        )

        // Item 5: Streak Freeze
        BoostItemRow(
            title = "❄️ Заморозить серию дней",
            description = "Предохраняет вашу серию от сгорания, симулируя активность прямо сегодня. Стоимость: 40 XP",
            costStr = "40 XP",
            enabled = profile.currentXp >= 40,
            onAction = { viewModel.freezeOverdue() }
        )

        Spacer(modifier = Modifier.height(40.dp))
    }
}

@Composable
fun BoostItemRow(
    title: String,
    description: String,
    costStr: String,
    enabled: Boolean,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onAction,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (costStr.contains("АКТИВ") || costStr.contains("ВКЛЮЧ")) MaterialTheme.colorScheme.tertiary 
                                     else MaterialTheme.colorScheme.primary
                )
            ) {
                Text(
                    text = if (costStr.contains("АКТИВ") || costStr.contains("ВКЛЮЧ")) costStr else "Приобрести за $costStr",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

// ======================== SUB TAB 3: STRATEGIC INVESTMENTS ========================

@Composable
fun InvestmentTabContent(
    profile: GamificationProfile,
    viewModel: TaskViewModel
) {
    val isInvestmentActive = profile.isInvestmentActive()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "XP Инвест-Фонд",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onBackground
        )

        if (!isInvestmentActive) {
            Text(
                text = "Инвестируйте ваш XP в долгосрочную стратегию развития! " +
                        "Вложите определенное количество опыта и завершите указанное количество " +
                        "задач во время действия вклада, чтобы получить до +30% прибыли! Если вы проявите 0 активности, вы потеряете часть вклада.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Investment Tiers
            val tiers = listOf(
                Pair(100, "Начинающий трейдер (3 задачи)"),
                Pair(250, "Уверенный инвестор (5 задач)"),
                Pair(500, "Финансовый магнат (10 задач)")
            )

            tiers.forEach { (amount, label) ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                label,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Награда: до ${ (amount * 1.30).toInt() } XP при успехе",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Button(
                            onClick = { viewModel.startInvestment(amount) },
                            enabled = profile.currentXp >= amount,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Вложить $amount XP", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        } else {
            // Active investment status
            val completed = profile.tasksCompletedSinceInvestment
            val required = profile.tasksRequiredForInvestment
            val investRatio = if (required > 0) completed.toFloat() / required else 0f

            // Dynamic projection status text
            val (statusText, statusColor) = when {
                completed >= required -> Pair("Сверх-высокая активность! Прогноз: +30% прибыли 📈", Color(0xFF10B981))
                completed >= required / 2 -> Pair("Средняя активность. Прогноз: +10% прибыли 📊", Color(0xFFF59E0B))
                else -> Pair("Низкая активность! Прогноз: -10% убытка 📉", Color(0xFFEF4444))
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        "Активный инвестиционный вклад",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Сумма депозита:", style = MaterialTheme.typography.bodyMedium)
                        Text("${profile.investedAmount} XP", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Выполнено задач во вкладе:", style = MaterialTheme.typography.bodyMedium)
                        Text("$completed / $required", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    LinearProgressIndicator(progress = { investRatio.coerceIn(0f, 1f) }, 
                        
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = statusColor
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = { viewModel.claimInvestment() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text(
                            "Закрыть вклад и забрать выплату",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(40.dp))
    }
}

@Composable
fun MiniStatCard(
    title: String,
    value: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = color.copy(alpha = 0.15f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    value,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
