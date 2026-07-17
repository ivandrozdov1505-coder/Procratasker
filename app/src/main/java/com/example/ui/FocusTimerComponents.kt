package com.example.ui

import android.content.Context
import android.os.Vibrator
import android.os.VibrationEffect
import android.os.Build
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Task
import com.example.ui.theme.PriorityHigh
import com.example.ui.theme.PriorityLow
import com.example.ui.theme.PriorityMedium
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class TimerMode(val displayName: String, val durationMinutes: Int, val themeColor: Color) {
    FOCUS("Фокус", 25, Color(0xFFEF4444)),
    SHORT_BREAK("Перерыв", 5, Color(0xFF10B981)),
    LONG_BREAK("Отдых", 15, Color(0xFF3B82F6))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusTimerScreen(
    tasks: List<Task>,
    onToggleTaskComplete: (Task) -> Unit,
    modifier: Modifier = Modifier,
    isScrollable: Boolean = true
) {
    var selectedMode by remember { mutableStateOf(TimerMode.FOCUS) }
    var scaleTimeRemaining by remember(selectedMode) { mutableStateOf(selectedMode.durationMinutes * 60) }
    var timeRemaining by remember(selectedMode) { mutableStateOf(selectedMode.durationMinutes * 60) }
    var isRunning by remember { mutableStateOf(false) }

    var selectedTaskForFocus by remember { mutableStateOf<Task?>(null) }
    var showTaskPicker by remember { mutableStateOf(false) }
    var sessionsCompleted by remember { mutableStateOf(0) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Countdown ticking effect
    LaunchedEffect(isRunning, timeRemaining) {
        if (isRunning && timeRemaining > 0) {
            delay(1000)
            timeRemaining -= 1
        } else if (isRunning && timeRemaining == 0) {
            isRunning = false
            triggerSessionEndFeedback(context)
            if (selectedMode == TimerMode.FOCUS) {
                sessionsCompleted += 1
            }
            // Cycle modes automatically or prompt
            selectedMode = if (selectedMode == TimerMode.FOCUS) {
                if (sessionsCompleted % 4 == 0) TimerMode.LONG_BREAK else TimerMode.SHORT_BREAK
            } else {
                TimerMode.FOCUS
            }
            timeRemaining = selectedMode.durationMinutes * 60
        }
    }

    // Dynamic advice/quote matching the timer status
    val quotes = remember(selectedMode) {
        when (selectedMode) {
            TimerMode.FOCUS -> listOf(
                "«Думайте только о текущей задаче. Солнечные лучи не жгут, пока не сфокусированы.»",
                "«Секрет успеха — начать прямо сейчас. Сделайте первый шаг!»",
                "«Даже самый малый прогресс приближает вас к достижению большой цели.»",
                "«Сосредоточьтесь на том, что находится перед вами, а не на горизонте задач.»"
            )
            else -> listOf(
                "«Хороший перерыв освежает разум и готовит к новым победам.»",
                "«Время дать глазам отдохнуть. Сделайте разминку или глубокий вдох.»",
                "«Отдых — это тоже часть продуктивной работы. Наберитесь сил!»",
                "«Отвлекитесь от экрана на несколько минут. Вы заслужили отдых!»"
            )
        }
    }

    var currentQuoteIndex by remember(selectedMode) { mutableStateOf(0) }
    LaunchedEffect(selectedMode) {
        currentQuoteIndex = (quotes.indices).random()
    }

    val columnModifier = if (isScrollable) {
        modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState())
    } else {
        modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    }

    Column(
        modifier = columnModifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Tab Mode Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TimerMode.values().forEach { mode ->
                val isCurrent = selectedMode == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isCurrent) mode.themeColor else Color.Transparent)
                        .clickable {
                            isRunning = false
                            selectedMode = mode
                            timeRemaining = mode.durationMinutes * 60
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.displayName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isCurrent) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                    )
                }
            }
        }

        // Circular Timer Visualizer
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(260.dp)
                .padding(10.dp)
        ) {
            val progress = remember(timeRemaining, selectedMode) {
                val totalSec = selectedMode.durationMinutes * 60
                if (totalSec > 0) timeRemaining.toFloat() / totalSec else 1f
            }

            // Outer ring gradient effect
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 14.dp.toPx()
                // Track
                drawCircle(
                    color = selectedMode.themeColor.copy(alpha = 0.1f),
                    style = Stroke(width = strokeWidth)
                )
                // Colored progress bar
                drawArc(
                    color = selectedMode.themeColor,
                    startAngle = -90f,
                    sweepAngle = progress * 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            // Internal Readouts
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                val minutesRemaining = timeRemaining / 60
                val secondsRemaining = timeRemaining % 60
                val timeFormatted = String.format("%02d:%02d", minutesRemaining, secondsRemaining)

                Text(
                    text = timeFormatted,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = (-1).sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                
                Spacer(modifier = Modifier.height(4.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(selectedMode.themeColor.copy(alpha = 0.15f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isRunning) "Идёт фокусировка" else "Таймер паузы",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = selectedMode.themeColor
                    )
                }
            }
        }

        // Timer Control Handles
        Row(
            modifier = Modifier.width(260.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Reset Button
            IconButton(
                onClick = {
                    isRunning = false
                    timeRemaining = selectedMode.durationMinutes * 60
                },
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .shadow(2.dp, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Replay,
                    contentDescription = "Сброс таймера",
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }

            // Main Play/Pause Button
            FloatingActionButton(
                onClick = { isRunning = !isRunning },
                containerColor = selectedMode.themeColor,
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier.size(68.dp)
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "Старт / Пауза",
                    modifier = Modifier.size(36.dp)
                )
            }

            // Skip / Complete Button
            IconButton(
                onClick = {
                    isRunning = false
                    timeRemaining = 0
                },
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .shadow(2.dp, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.SkipNext,
                    contentDescription = "Пропустить",
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        }

        // Associated Task Picker Binder Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(2.dp, RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TaskAlt,
                            contentDescription = null,
                            tint = selectedMode.themeColor
                        )
                        Text(
                            text = "Связать с задачей",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    TextButton(onClick = { showTaskPicker = true }) {
                        Text("Выбрать", color = selectedMode.themeColor)
                    }
                }

                if (selectedTaskForFocus != null) {
                    val task = selectedTaskForFocus!!
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(selectedMode.themeColor.copy(alpha = 0.06f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (task.description.isNotBlank()) {
                                Text(
                                    text = task.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                    maxLines = 1
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                isRunning = false
                                onToggleTaskComplete(task)
                                selectedTaskForFocus = null
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Завершить прямо отсюда",
                                tint = selectedMode.themeColor
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Фокусировка идет без привязки к конкретной задаче",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Stats Banner & Custom Motivational Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(2.dp, RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = selectedMode.themeColor.copy(alpha = 0.04f)
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Вдохновение сессии",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = selectedMode.themeColor
                    )
                    
                    Text(
                        text = "Выполнено: $sessionsCompleted 🍅",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }

                Text(
                    text = quotes[currentQuoteIndex],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(100.dp))
    }

    // Task Selection Dialogue modal
    if (showTaskPicker) {
        AlertDialog(
            onDismissRequest = { showTaskPicker = false },
            title = { Text("Выберите задачу для фокуса") },
            text = {
                val activeTasks = remember(tasks) { tasks.filter { !it.isCompleted } }
                if (activeTasks.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "У вас нет активных задач!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(items = activeTasks, key = { it.id }) { task ->
                            Card(
                                onClick = {
                                    selectedTaskForFocus = task
                                    showTaskPicker = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selectedTaskForFocus?.id == task.id) {
                                        selectedMode.themeColor.copy(alpha = 0.12f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(
                                                color = getCategoryColor(task.category),
                                                shape = CircleShape
                                            )
                                    )
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = getCategoryIcon(task.category),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTaskPicker = false }) {
                    Text("Закрыть", color = selectedMode.themeColor)
                }
            }
        )
    }
}

private fun triggerSessionEndFeedback(context: Context) {
    try {
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        if (vibrator.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(800, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                vibrator.vibrate(800)
            }
        }
    } catch (e: Exception) {
        // Safe fall back
    }
}
