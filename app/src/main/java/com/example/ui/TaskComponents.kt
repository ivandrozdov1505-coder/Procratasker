package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Task
import com.example.data.TaskPriority
import com.example.data.Subtask
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Category mappings
data class CategoryItem(
    val name: String,
    val icon: ImageVector,
    val color: Color
)

val Categories = listOf(
    CategoryItem("Личное", Icons.Default.Person, CatPersonalColor),
    CategoryItem("Работа", Icons.Default.Work, CatWorkColor),
    CategoryItem("Учеба", Icons.Default.School, CatStudyColor),
    CategoryItem("Покупки", Icons.Default.ShoppingCart, CatShoppingColor),
    CategoryItem("Здоровье", Icons.Default.Favorite, CatHealthColor),
    CategoryItem("Челлендж", Icons.Default.Star, Color(0xFF8B5CF6)),
    CategoryItem("Другое", Icons.AutoMirrored.Filled.List, CatOtherColor)
)

fun getCategoryColor(name: String): Color {
    return Categories.find { it.name.equals(name, ignoreCase = true) }?.color ?: CatOtherColor
}

fun getCategoryIcon(name: String): ImageVector {
    return Categories.find { it.name.equals(name, ignoreCase = true) }?.icon ?: Icons.AutoMirrored.Filled.List
}

fun formatDueDate(timestamp: Long?): String {
    if (timestamp == null) return "Без срока"
    val sdf = SimpleDateFormat("d MMMM yyyy", Locale("ru"))
    return sdf.format(Date(timestamp))
}

fun getPriorityColor(priority: TaskPriority): Color {
    return when (priority) {
        TaskPriority.LOW -> PriorityLow
        TaskPriority.MEDIUM -> PriorityMedium
        TaskPriority.HIGH -> PriorityHigh
    }
}

@Composable
fun TaskCard(
    task: Task,
    onToggleComplete: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: (() -> Unit)? = null,
    onUpdateTask: ((Task) -> Unit)? = null,
    onPostponeTask: ((Task) -> Unit)? = null,
    allTasks: List<Task> = emptyList(),
    onViewDetails: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val categoryColor = getCategoryColor(task.category)
    val priorityColor = getPriorityColor(task.priority)
    
    // Local animatable state to allow strike-through animation to fully complete before updates
    var isCompletedLocal by remember(task.isCompleted) { mutableStateOf(task.isCompleted) }
    val coroutineScope = rememberCoroutineScope()

    val strikethroughProgress by animateFloatAsState(
        targetValue = if (isCompletedLocal) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "strikethrough_progress"
    )

    val textColor by animateColorAsState(
        targetValue = if (isCompletedLocal) {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(durationMillis = 350),
        label = "text_color"
    )

    val checkScale by animateFloatAsState(
        targetValue = if (isCompletedLocal) 1f else 0.8f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "check_scale"
    )

    var subtasksExpanded by remember { mutableStateOf(false) }
    var isCardExpanded by remember { mutableStateOf(false) }
    var newSubtaskTitle by remember { mutableStateOf("") }
    var showDelegateDialog by remember { mutableStateOf(false) }

    // Pulsing anim state for overdue tasks
    val isOverdue = !isCompletedLocal && task.dueDate != null && run {
        val todayLocal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (task.dueDate >= todayLocal.timeInMillis) {
            false
        } else {
            val localCal = Calendar.getInstance().apply { timeInMillis = task.dueDate }
            val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = task.dueDate }
            val currentLocal = Calendar.getInstance()
            val currentUtc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
            val isTodayLocal = localCal.get(Calendar.YEAR) == currentLocal.get(Calendar.YEAR) &&
                    localCal.get(Calendar.DAY_OF_YEAR) == currentLocal.get(Calendar.DAY_OF_YEAR)
            val isTodayUtc = utcCal.get(Calendar.YEAR) == currentUtc.get(Calendar.YEAR) &&
                    utcCal.get(Calendar.DAY_OF_YEAR) == currentUtc.get(Calendar.DAY_OF_YEAR)
            !isTodayLocal && !isTodayUtc
        }
    }
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    // Animated card opacity and scale for state changes
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("task_item_card_${task.id}")
            .shadow(
                elevation = if (isCompletedLocal) 1.dp else 4.dp,
                shape = androidx.compose.foundation.shape.CircleShape
            )
            .clickable { onViewDetails?.invoke() ?: run { isCardExpanded = !isCardExpanded } },
        shape = androidx.compose.foundation.shape.CircleShape,
        colors = CardDefaults.cardColors(
            containerColor = if (isCompletedLocal) {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = if (isOverdue) {
            BorderStroke(1.5.dp, PriorityHigh.copy(alpha = pulseAlpha))
        } else if (isCompletedLocal) {
            null
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                // Asymmetric Left Indicator for Priority
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(6.dp)
                        .background(
                            if (isCompletedLocal) priorityColor.copy(alpha = 0.4f) else priorityColor
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    // Top row containing Checkbox, Title and Description
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                        // Interactive Custom Circle Checkbox
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp) // alignment with text top
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isCompletedLocal) categoryColor.copy(alpha = 0.15f) else Color.Transparent
                                )
                                .clickable {
                                    isCompletedLocal = !isCompletedLocal
                                    if (isCompletedLocal) {
                                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                    }
                                    coroutineScope.launch {
                                        kotlinx.coroutines.delay(350)
                                        onToggleComplete()
                                    }
                                }
                                .testTag("task_checkbox_${task.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCompletedLocal) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Завершено",
                                    tint = categoryColor,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .scale(checkScale)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.RadioButtonUnchecked,
                                    contentDescription = "Не завершено",
                                    tint = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .scale(checkScale)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        // Task Details Column (middle)
                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier.drawWithContent {
                                    drawContent()
                                    if (strikethroughProgress > 0f) {
                                        val y = size.height / 2f
                                        drawLine(
                                            color = textColor.copy(alpha = 0.6f),
                                            start = Offset(0f, y),
                                            end = Offset(size.width * strikethroughProgress, y),
                                            strokeWidth = 2.dp.toPx()
                                        )
                                    }
                                }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = textColor,
                                        maxLines = if (isCardExpanded) Int.MAX_VALUE else 1,
                                        overflow = if (isCardExpanded) TextOverflow.Clip else TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isOverdue) {
                                        Text(
                                            text = " • ПРОСРОЧЕНО!",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = PriorityHigh.copy(alpha = pulseAlpha),
                                            modifier = Modifier.padding(start = 4.dp)
                                        )
                                    }
                                }
                            }

                            if (task.description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = task.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isCompletedLocal) {
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                    },
                                    maxLines = if (isCardExpanded) Int.MAX_VALUE else 2,
                                    overflow = if (isCardExpanded) TextOverflow.Clip else TextOverflow.Ellipsis
                                )
                            }

                            // --- LINKED TASKS CHIPS ---
                            val linkedIds = task.getLinkedTaskIds()
                            val linkedTasks = allTasks.filter { linkedIds.contains(it.id) }
                            if (linkedTasks.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Link,
                                        contentDescription = "Связанные задачи",
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Связи:",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                                    )
                                    linkedTasks.forEach { lt ->
                                        val statusLabel = if (lt.isCompleted) "✔️" else "⏳"
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                                                .padding(horizontal = 6.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = "${lt.title} $statusLabel",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Bottom row containing Badges (left-aligned under title) and Actions (right-aligned)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 44.dp), // indent to align with Title text (28dp checkbox + 16dp spacer = 44dp)
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Badges Row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState())
                        ) {
                            // Category pill badge
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(categoryColor.copy(alpha = if (isCompletedLocal) 0.06f else 0.12f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = getCategoryIcon(task.category),
                                        contentDescription = null,
                                        tint = if (isCompletedLocal) categoryColor.copy(alpha = 0.5f) else categoryColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = task.category,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = if (isCompletedLocal) categoryColor.copy(alpha = 0.5f) else categoryColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Due Date badge
                            if (task.dueDate != null) {
                                val dateColor = if (isOverdue) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = if (isCompletedLocal) 0.3f else 0.6f)
                                val bgColor = if (isOverdue) PriorityHigh.copy(alpha = 0.85f) else Color.Transparent
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(bgColor)
                                        .padding(horizontal = if (isOverdue) 6.dp else 0.dp, vertical = if (isOverdue) 2.dp else 0.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarMonth,
                                        contentDescription = "Срок",
                                        tint = dateColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = if (isOverdue && !isCompletedLocal) "Просрочено: ${formatDueDate(task.dueDate)}" else formatDueDate(task.dueDate),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isOverdue) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = dateColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Subtasks summary Badge / Trigger
                            val subtaskList = task.getSubtasks()
                            val completedCount = subtaskList.count { it.isDone }
                            val totalCount = subtaskList.size
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                                    .clickable { subtasksExpanded = !subtasksExpanded }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.List,
                                    contentDescription = "Чеклист подзадач",
                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isCompletedLocal) 0.3f else 0.6f),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = if (totalCount == 0) "Подзадачи" else "$completedCount из $totalCount",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isCompletedLocal) 0.4f else 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Edit & Delete Action Buttons
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Quick Matrix quadrant cycling switch
                            if (onUpdateTask != null) {
                                IconButton(
                                    onClick = {
                                        val nextImportant = when {
                                            task.isImportant && task.isUrgent -> true // Q1 to Q2
                                            task.isImportant && !task.isUrgent -> false // Q2 to Q3
                                            !task.isImportant && task.isUrgent -> false // Q3 to Q4
                                            else -> true // Q4 to Q1
                                        }
                                        val nextUrgent = when {
                                            task.isImportant && task.isUrgent -> false // Q1 to Q2
                                            task.isImportant && !task.isUrgent -> true // Q2 to Q3
                                            !task.isImportant && task.isUrgent -> false // Q3 to Q4
                                            else -> true // Q4 to Q1
                                        }
                                        onUpdateTask(task.copy(isImportant = nextImportant, isUrgent = nextUrgent))
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SwapCalls,
                                        contentDescription = "Сменить квадрант",
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = if (isCompletedLocal) 0.3f else 0.7f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            // Snooze (+1 Day) Button
                            if (onPostponeTask != null || onUpdateTask != null) {
                                IconButton(
                                    onClick = {
                                        if (onPostponeTask != null) {
                                            onPostponeTask(task)
                                        } else if (onUpdateTask != null) {
                                            val newDueDate = (task.dueDate ?: System.currentTimeMillis()) + 86_400_000L
                                            onUpdateTask(task.copy(dueDate = newDueDate))
                                        }
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = "Отложить на 1 день",
                                        tint = MaterialTheme.colorScheme.tertiary.copy(alpha = if (isCompletedLocal) 0.3f else 0.7f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            // Duplicate Button
                            if (onDuplicate != null) {
                                IconButton(
                                    onClick = onDuplicate,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Дублировать",
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = if (isCompletedLocal) 0.3f else 0.7f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            // Delegation button (For Q3 Tasks)
                            if (!task.isImportant && task.isUrgent) {
                                IconButton(
                                    onClick = { showDelegateDialog = true },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Reply,
                                        contentDescription = "Делегировать",
                                        tint = Color(0xFFF59E0B).copy(alpha = if (isCompletedLocal) 0.3f else 0.8f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = onEdit,
                                modifier = Modifier.size(32.dp).testTag("task_edit_button_${task.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Редактировать",
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = if (isCompletedLocal) 0.4f else 0.8f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.size(32.dp).testTag("task_delete_button_${task.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Удалить",
                                    tint = PriorityHigh.copy(alpha = if (isCompletedLocal) 0.4f else 0.8f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Accordion dropdown list of subtasks
            if (subtasksExpanded) {
                val subtaskList = task.getSubtasks()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.04f))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                    
                    Text(
                        text = "Чеклист подзадач",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )

                    subtaskList.forEachIndexed { idx, sub ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = sub.isDone,
                                onCheckedChange = { checked ->
                                    val updatedList = subtaskList.toMutableList()
                                    updatedList[idx] = sub.copy(isDone = checked)
                                    onUpdateTask?.invoke(task.withSubtasks(updatedList))
                                },
                                modifier = Modifier.size(24.dp)
                            )
                            
                            Text(
                                text = sub.title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (sub.isDone) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (sub.isDone) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f) else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            
                            IconButton(
                                onClick = {
                                    val updatedList = subtaskList.toMutableList()
                                    updatedList.removeAt(idx)
                                    onUpdateTask?.invoke(task.withSubtasks(updatedList))
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Удалить подзадачу",
                                    tint = PriorityHigh.copy(alpha = 0.7f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    // Inline fast subtask creator text input
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        OutlinedTextField(
                            value = newSubtaskTitle,
                            onValueChange = { newSubtaskTitle = it },
                            placeholder = { Text("Добавить подзадачу...", fontSize = 12.sp) },
                            modifier = Modifier.weight(1f).height(44.dp),
                            textStyle = MaterialTheme.typography.bodyMedium,
                            shape = RoundedCornerShape(8.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            singleLine = true
                        )
                        
                        Button(
                            onClick = {
                                if (newSubtaskTitle.isNotBlank()) {
                                    val updatedList = subtaskList.toMutableList()
                                    updatedList.add(Subtask(newSubtaskTitle.trim(), false))
                                    onUpdateTask?.invoke(task.withSubtasks(updatedList))
                                    newSubtaskTitle = ""
                                }
                            },
                            modifier = Modifier.height(40.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = "Добавить", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    // Modal delegation shared Dialog popup handler
    if (showDelegateDialog) {
        val context = LocalContext.current
        var delegateMessage by remember {
            val dateFormat = SimpleDateFormat("d MMMM", Locale("ru"))
            val dateStr = task.dueDate?.let { dateFormat.format(Date(it)) } ?: "без срока"
            mutableStateOf(
                """
                Привет! Можешь помочь мне выполнить задачу из списка дел? 🙌
                
                📌 Задача: ${task.title}
                ${if (task.description.isNotBlank()) "📝 Детали: " + task.description else ""}
                📅 Срок выполнения: $dateStr
                
                Спасибо огромное за выручку!
                """.trimIndent()
            )
        }

        AlertDialog(
            onDismissRequest = { showDelegateDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(imageVector = Icons.Default.Group, contentDescription = null, tint = Color(0xFFF59E0B))
                    Text("Делегировать задачу", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Предпросмотр сообщения для Telegram / WhatsApp:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    OutlinedTextField(
                        value = delegateMessage,
                        onValueChange = { delegateMessage = it },
                        modifier = Modifier.fillMaxWidth().height(160.dp),
                        textStyle = MaterialTheme.typography.bodyMedium,
                        maxLines = 6
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val sendIntent = android.content.Intent().apply {
                            action = android.content.Intent.ACTION_SEND
                            putExtra(android.content.Intent.EXTRA_TEXT, delegateMessage)
                            type = "text/plain"
                        }
                        val shareIntent = android.content.Intent.createChooser(sendIntent, "Делегировать через...")
                        context.startActivity(shareIntent)
                        showDelegateDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = "Поделиться", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text("Отправить в мессенджер", color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showDelegateDialog = false }) {
                    Text("Отмена")
                }
            }
        )
    }
}

@Composable
fun TaskStatsBanner(
    stats: TaskStats,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("task_stats_banner")
            .shadow(6.dp, RoundedCornerShape(24.dp)),
        shape = androidx.compose.foundation.shape.CircleShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.04f)
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Прогресс задач",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (stats.total == 0) "Задач нет" else "Выполнено ${stats.completed} из ${stats.total}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }

                    // Progress Percentage Circle Ring or Text Badge
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(54.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                shape = CircleShape
                            )
                    ) {
                        Text(
                            text = "${stats.completionPercentage}%",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Custom styled Line Progress Bar with animations
                LinearProgressIndicator(
                    progress = { if (stats.total > 0) stats.completed.toFloat() / stats.total else 0f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Mini informational counters row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(PriorityLow, CircleShape)
                        )
                        Text(
                            text = "Активные: ${stats.active}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                        )
                    }

                    if (stats.uncompletedHighPriority > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(PriorityHigh, CircleShape)
                            )
                            Text(
                                text = "Важные: ${stats.uncompletedHighPriority}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = PriorityHigh
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f), CircleShape)
                        )
                        Text(
                            text = "Всего: ${stats.total}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskAddEditDialog(
    task: Task? = null, // If null, we are adding. If not null we are editing.
    allAvailableTasks: List<Task> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        priority: TaskPriority,
        category: String,
        dueDate: Long?,
        isImportant: Boolean,
        isUrgent: Boolean,
        subtasks: List<Subtask>,
        linkedTaskIds: List<Int>
    ) -> Unit
) {
    var title by remember { mutableStateOf(task?.title ?: "") }
    var description by remember { mutableStateOf(task?.description ?: "") }
    var priority by remember { mutableStateOf(task?.priority ?: TaskPriority.MEDIUM) }
    var category by remember { mutableStateOf(task?.category ?: "Личное") }
    var dueDate by remember { mutableStateOf(task?.dueDate) }
    var isImportant by remember { mutableStateOf(task?.isImportant ?: false) }
    var isUrgent by remember { mutableStateOf(task?.isUrgent ?: false) }

    var showDatePicker by remember { mutableStateOf(false) }
    var titleError by remember { mutableStateOf(false) }

    var subtasksList by remember { mutableStateOf(task?.getSubtasks() ?: emptyList<Subtask>()) }
    var newSubtaskText by remember { mutableStateOf("") }
    
    var selectedLinkedTaskIds by remember { mutableStateOf(task?.getLinkedTaskIds() ?: emptyList<Int>()) }
    var showLinkedTasksDropdown by remember { mutableStateOf(false) }

    val isEditing = task != null && task.id != 0

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        ),
        modifier = Modifier
            .fillMaxWidth(0.95f)
            .widthIn(max = 600.dp)
            .windowInsetsPadding(WindowInsets.ime)
            .padding(vertical = 24.dp),
        title = {
            Text(
                text = if (isEditing) "Редактировать задачу" else "Новая задача",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Name textfield
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (it.isNotBlank()) titleError = false
                    },
                    label = { Text("Что нужно сделать?") },
                    placeholder = { Text("Название задачи") },
                    isError = titleError,
                    supportingText = {
                        if (titleError) {
                            Text("Название обязательно к заполнению", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_input_title"),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Edit, contentDescription = null)
                    }
                )

                // Description textfield
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Описание / Заметки") },
                    placeholder = { Text("Дополнительные детали...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_input_description"),
                    maxLines = 3,
                    leadingIcon = {
                        Icon(imageVector = Icons.AutoMirrored.Filled.Notes, contentDescription = null)
                    }
                )

                // Category Selection with Horizon Pill Chips
                Column {
                    Text(
                        text = "Категория",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Categories.forEach { cat ->
                            val isSelected = category == cat.name
                            FilterChip(
                                selected = isSelected,
                                onClick = { category = cat.name },
                                label = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = cat.icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(text = cat.name)
                                    }
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = cat.color.copy(alpha = 0.2f),
                                    selectedLabelColor = cat.color,
                                    selectedLeadingIconColor = cat.color
                                ),
                                modifier = Modifier.testTag("chip_category_${cat.name}")
                            )
                        }
                    }
                }

                // Priority segmented selection buttons
                Column {
                    Text(
                        text = "Приоритет",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TaskPriority.values().forEach { pr ->
                            val isSelected = priority == pr
                            val prColor = getPriorityColor(pr)
                            Button(
                                onClick = { priority = pr },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("priority_button_${pr.name}"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) prColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.1f),
                                    contentColor = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Default.Flag else Icons.Default.OutlinedFlag,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = pr.displayName,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                // Eisenhower Matrix properties with an interactive visual 2x2 grid
                Column {
                    Text(
                        text = "Матрица Эйзенхауэра (Выберите квадрант)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    // Visual 2x2 quadrant selector grid
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Q1 Card (Важно & Срочно)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(60.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isImportant && isUrgent) Color(0xFFEF4444).copy(alpha = 0.15f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                    )
                                    .clickable {
                                        isImportant = true
                                        isUrgent = true
                                    }
                                    .padding(8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("🎯 Квадрант I", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = if (isImportant && isUrgent) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurface)
                                    Text("Сделать сейчас", style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                }
                            }

                            // Q2 Card (Важно & He Срочно)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(60.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isImportant && !isUrgent) Color(0xFF10B981).copy(alpha = 0.15f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                    )
                                    .clickable {
                                        isImportant = true
                                        isUrgent = false
                                    }
                                    .padding(8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("📅 Квадрант II", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = if (isImportant && !isUrgent) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurface)
                                    Text("Запланировать", style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Q3 Card (Не важно & Срочно)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(60.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (!isImportant && isUrgent) Color(0xFFF59E0B).copy(alpha = 0.15f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                    )
                                    .clickable {
                                        isImportant = false
                                        isUrgent = true
                                    }
                                    .padding(8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("👥 Квадрант III", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = if (!isImportant && isUrgent) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurface)
                                    Text("Делегировать", style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                }
                            }

                            // Q4 Card (Не важно & Не Срочно)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(60.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (!isImportant && !isUrgent) Color(0xFF64748B).copy(alpha = 0.15f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                    )
                                    .clickable {
                                        isImportant = false
                                        isUrgent = false
                                    }
                                    .padding(8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("🗑️ Квадрант IV", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = if (!isImportant && !isUrgent) Color(0xFF64748B) else MaterialTheme.colorScheme.onSurface)
                                    Text("Минимизировать", style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Important state Switch
                        Card(
                            onClick = { isImportant = !isImportant },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("matrix_important_toggle"),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isImportant) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)
                            ),
                            border = if (isImportant) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        tint = if (isImportant) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Важно",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (isImportant) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                    )
                                }
                                Switch(
                                    checked = isImportant,
                                    onCheckedChange = { isImportant = it },
                                    thumbContent = if (isImportant) {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(SwitchDefaults.IconSize)
                                            )
                                        }
                                    } else null
                                )
                            }
                        }

                        // Urgent state Switch
                        Card(
                            onClick = { isUrgent = !isUrgent },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("matrix_urgent_toggle"),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isUrgent) PriorityHigh.copy(alpha = 0.12f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)
                            ),
                            border = if (isUrgent) BorderStroke(1.5.dp, PriorityHigh) else null
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Bolt,
                                        contentDescription = null,
                                        tint = if (isUrgent) PriorityHigh else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Срочно",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (isUrgent) PriorityHigh else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                    )
                                }
                                Switch(
                                    checked = isUrgent,
                                    onCheckedChange = { isUrgent = it },
                                    thumbContent = if (isUrgent) {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(SwitchDefaults.IconSize)
                                            )
                                        }
                                    } else null,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = PriorityHigh,
                                        checkedTrackColor = PriorityHigh.copy(alpha = 0.4f)
                                    )
                                )
                            }
                        }
                    }
                }

                // Due Date input click button with preset shortcut tablets
                Column {
                    Text(
                        text = "Срок выполнения",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    
                    // Shortcut presets row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val calendar = Calendar.getInstance()
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                                .clickable {
                                    dueDate = System.currentTimeMillis()
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Сегодня", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                        }
                        
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                                .clickable {
                                    calendar.timeInMillis = System.currentTimeMillis()
                                    calendar.add(Calendar.DAY_OF_YEAR, 1)
                                    dueDate = calendar.timeInMillis
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Завтра", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                                .clickable {
                                    calendar.timeInMillis = System.currentTimeMillis()
                                    calendar.add(Calendar.DAY_OF_YEAR, 3)
                                    dueDate = calendar.timeInMillis
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("+3 Дня", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                                .clickable {
                                    calendar.timeInMillis = System.currentTimeMillis()
                                    calendar.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                                    calendar.add(Calendar.WEEK_OF_YEAR, 1)
                                    dueDate = calendar.timeInMillis
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Пн сл. недели", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showDatePicker = true }
                            .testTag("date_picker_trigger_card"),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = "Выбор даты",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (dueDate == null) "Без установленного срока" else formatDueDate(dueDate),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (dueDate == null) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (dueDate != null) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .clickable { dueDate = null }
                                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Очистить срок",
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // --- SUBTASKS SECTION ---
                    Column {
                        Text(
                            text = "Подпункты задачи",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        
                        // List of already added subtasks
                        subtasksList.forEachIndexed { index, subtask ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                            ) {
                                Checkbox(
                                    checked = subtask.isDone,
                                    onCheckedChange = { checked ->
                                        subtasksList = subtasksList.toMutableList().apply {
                                            this[index] = subtask.copy(isDone = checked)
                                        }
                                    }
                                )
                                Text(
                                    text = subtask.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        subtasksList = subtasksList.toMutableList().apply {
                                            removeAt(index)
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Удалить подпункт",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        // Add Subtask input row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        ) {
                            OutlinedTextField(
                                value = newSubtaskText,
                                onValueChange = { newSubtaskText = it },
                                placeholder = { Text("Новый подпункт...", fontSize = 12.sp) },
                                modifier = Modifier.weight(1f).height(48.dp),
                                textStyle = MaterialTheme.typography.bodyMedium,
                                shape = RoundedCornerShape(8.dp),
                                singleLine = true
                            )
                            Button(
                                onClick = {
                                    if (newSubtaskText.isNotBlank()) {
                                        subtasksList = subtasksList + Subtask(newSubtaskText.trim(), false)
                                        newSubtaskText = ""
                                    }
                                },
                                modifier = Modifier.height(48.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = "Добавить")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // --- LINKED TASKS SECTION ---
                    Column {
                        Text(
                            text = "Связанные задачи",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        // We filter out the current task itself so a task can't link to itself
                        val otherTasks = allAvailableTasks.filter { it.id != (task?.id ?: 0) && !it.isCompleted }

                        if (otherTasks.isEmpty()) {
                            Text(
                                text = "Нет других активных задач для связывания.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        } else {
                            // Toggle button/card for linking list
                            OutlinedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showLinkedTasksDropdown = !showLinkedTasksDropdown },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Link,
                                            contentDescription = "Связанные задачи",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = if (selectedLinkedTaskIds.isEmpty()) "Связать с другими задачами..." else "Выбрано связанных задач: ${selectedLinkedTaskIds.size}",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    Icon(
                                        imageVector = if (showLinkedTasksDropdown) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Развернуть"
                                    )
                                }
                            }

                            if (showLinkedTasksDropdown) {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        otherTasks.forEach { otherTask ->
                                            val isLinked = selectedLinkedTaskIds.contains(otherTask.id)
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        selectedLinkedTaskIds = if (isLinked) {
                                                            selectedLinkedTaskIds - otherTask.id
                                                        } else {
                                                            selectedLinkedTaskIds + otherTask.id
                                                        }
                                                    }
                                                    .padding(vertical = 4.dp, horizontal = 8.dp)
                                            ) {
                                                Checkbox(
                                                    checked = isLinked,
                                                    onCheckedChange = { checked ->
                                                        selectedLinkedTaskIds = if (checked == true) {
                                                            selectedLinkedTaskIds + otherTask.id
                                                        } else {
                                                            selectedLinkedTaskIds - otherTask.id
                                                        }
                                                    }
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column {
                                                    Text(
                                                        text = otherTask.title,
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                                    )
                                                    if (otherTask.description.isNotBlank()) {
                                                        Text(
                                                            text = otherTask.description,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        titleError = true
                    } else {
                        onSave(title, description, priority, category, dueDate, isImportant, isUrgent, subtasksList, selectedLinkedTaskIds)
                    }
                },
                modifier = Modifier.testTag("dialog_save_button")
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dialog_cancel_button")
            ) {
                Text("Отмена", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            }
        }
    )

    // Android/Material 3 inline Date Picker
    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = dueDate ?: Calendar.getInstance().apply {
                // Default to tomorrow
                add(Calendar.DAY_OF_YEAR, 1)
            }.timeInMillis
        )

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dueDate = datePickerState.selectedDateMillis
                        showDatePicker = false
                    }
                ) {
                    Text("Выбрать")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Отмена")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailDialog(
    task: Task,
    allTasks: List<Task> = emptyList(),
    onDismiss: () -> Unit,
    onUpdateTask: (Task) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPostponeTask: ((Task) -> Unit)? = null,
    onDuplicate: (() -> Unit)? = null,
    onNavigateToTask: ((Int) -> Unit)? = null
) {
    val categoryColor = getCategoryColor(task.category)
    val categoryIcon = getCategoryIcon(task.category)
    val priorityColor = getPriorityColor(task.priority)
    val subtaskList = task.getSubtasks()
    var newSubtaskText by remember { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()
    var isCompletedLocal by remember(task.isCompleted) { mutableStateOf(task.isCompleted) }

    val formattedCreatedDate = remember(task.createdAt) {
        val sdf = SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale("ru"))
        sdf.format(Date(task.createdAt))
    }
    
    val formattedDueDate = remember(task.dueDate) {
        task.dueDate?.let {
            val sdf = SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale("ru"))
            sdf.format(Date(it))
        }
    }

    val quadrantInfo = remember(task.isImportant, task.isUrgent) {
        when {
            task.isImportant && task.isUrgent -> Triple("Важно и Срочно (Квадрант I)", Color(0xFFEF4444), "🔥 Сделайте немедленно! Высокий приоритет.")
            task.isImportant && !task.isUrgent -> Triple("Важно, но не срочно (Квадрант II)", Color(0xFF10B981), "📅 Запланируйте время для этой задачи. Это инвестиция в будущее.")
            !task.isImportant && task.isUrgent -> Triple("Неважно, но срочно (Квадрант III)", Color(0xFFF59E0B), "👥 По возможности делегируйте или автоматизируйте.")
            else -> Triple("Неважно и не срочно (Квадрант IV)", Color(0xFF64748B), "🗑️ Подумайте о том, чтобы убрать эту задачу из списка.")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        ),
        modifier = Modifier
            .fillMaxWidth(0.95f)
            .widthIn(max = 600.dp)
            .windowInsetsPadding(WindowInsets.ime)
            .padding(vertical = 24.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(categoryColor.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = categoryIcon,
                            contentDescription = null,
                            tint = categoryColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = "Детали задачи",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Закрыть",
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Task Checkbox and Title Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(16.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(
                                if (isCompletedLocal) categoryColor.copy(alpha = 0.15f) else Color.Transparent
                            )
                            .border(
                                width = 2.dp,
                                color = if (isCompletedLocal) categoryColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                shape = CircleShape
                            )
                            .clickable {
                                isCompletedLocal = !isCompletedLocal
                                if (isCompletedLocal) {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                }
                                coroutineScope.launch {
                                    kotlinx.coroutines.delay(250)
                                    onUpdateTask(task.copy(isCompleted = isCompletedLocal, completedAt = if (isCompletedLocal) System.currentTimeMillis() else null))
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isCompletedLocal) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Завершено",
                                tint = categoryColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                textDecoration = if (isCompletedLocal) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = if (isCompletedLocal) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f) else MaterialTheme.colorScheme.onSurface
                        )
                        if (task.isCompleted && task.completedAt != null) {
                            val compSdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("ru"))
                            Text(
                                text = "Выполнено: ${compSdf.format(Date(task.completedAt))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = categoryColor.copy(alpha = 0.8f),
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }

                // Badges row (Category + Priority + Quadrant)
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Category Badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(categoryColor.copy(alpha = 0.15f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(categoryIcon, contentDescription = null, tint = categoryColor, modifier = Modifier.size(14.dp))
                            Text(task.category, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = categoryColor)
                        }
                    }

                    // Priority Badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(priorityColor.copy(alpha = 0.15f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Flag, contentDescription = null, tint = priorityColor, modifier = Modifier.size(14.dp))
                            Text("Приоритет: ${task.priority.displayName}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = priorityColor)
                        }
                    }

                    // Eisenhower Quadrant Badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(quadrantInfo.second.copy(alpha = 0.15f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(quadrantInfo.first, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = quadrantInfo.second)
                    }
                }

                // Eisenhower Quadrant tip card
                Card(
                    colors = CardDefaults.cardColors(containerColor = quadrantInfo.second.copy(alpha = 0.06f)),
                    border = BorderStroke(1.dp, quadrantInfo.second.copy(alpha = 0.15f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = quadrantInfo.second,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = quadrantInfo.third,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                        )
                    }
                }

                // Dates Section (Created and Due date)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), modifier = Modifier.size(16.dp))
                            Text(
                                text = "Создана: $formattedCreatedDate",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CalendarToday, contentDescription = null, tint = if (task.dueDate != null) categoryColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), modifier = Modifier.size(16.dp))
                            Text(
                                text = if (formattedDueDate != null) "Срок (дедлайн): $formattedDueDate" else "Срок: Не задан",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (formattedDueDate != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                    }
                }

                // Description/Notes Section
                Column {
                    Text(
                        text = "Описание / Заметки",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.padding(14.dp)) {
                            if (task.description.isNotBlank()) {
                                Text(
                                    text = task.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            } else {
                                Text(
                                    text = "Нет дополнительного описания или заметок к этой задаче.",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                                )
                            }
                        }
                    }
                }

                // Subtasks Section
                Column {
                    Text(
                        text = "Мини-задачи (${subtaskList.count { it.isDone }} из ${subtaskList.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (subtaskList.isNotEmpty()) {
                                subtaskList.forEachIndexed { idx, sub ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Checkbox(
                                            checked = sub.isDone,
                                            onCheckedChange = { checked ->
                                                val updatedList = subtaskList.toMutableList()
                                                updatedList[idx] = sub.copy(isDone = checked)
                                                onUpdateTask(task.withSubtasks(updatedList))
                                            },
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Text(
                                            text = sub.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                textDecoration = if (sub.isDone) TextDecoration.LineThrough else TextDecoration.None
                                            ),
                                            color = if (sub.isDone) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f) else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                val updatedList = subtaskList.toMutableList()
                                                updatedList.removeAt(idx)
                                                onUpdateTask(task.withSubtasks(updatedList))
                                            },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Удалить подзадачу",
                                                tint = PriorityHigh.copy(alpha = 0.7f),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = "У этой задачи нет мини-задач. Создайте первую ниже!",
                                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            // Inline fast subtask adding
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = newSubtaskText,
                                    onValueChange = { newSubtaskText = it },
                                    placeholder = { Text("Новая мини-задача...", fontSize = 13.sp) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp),
                                    textStyle = MaterialTheme.typography.bodyMedium,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    singleLine = true
                                )
                                IconButton(
                                    onClick = {
                                        if (newSubtaskText.isNotBlank()) {
                                            val updatedList = subtaskList.toMutableList()
                                            updatedList.add(Subtask(newSubtaskText.trim()))
                                            onUpdateTask(task.withSubtasks(updatedList))
                                            newSubtaskText = ""
                                        }
                                    },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(categoryColor.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Добавить подзадачу",
                                        tint = categoryColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Linked Tasks Section
                val linkedIds = task.getLinkedTaskIds()
                val linkedTasks = allTasks.filter { linkedIds.contains(it.id) }
                if (linkedTasks.isNotEmpty()) {
                    Column {
                        Text(
                            text = "Связанные задачи (${linkedTasks.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            linkedTasks.forEach { lt ->
                                val statusIcon = if (lt.isCompleted) "✔️" else "⏳"
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                        .clickable { onNavigateToTask?.invoke(lt.id) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(12.dp))
                                        Text(
                                            text = "${lt.title} $statusIcon",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Edit button
                Button(
                    onClick = {
                        onDismiss()
                        onEdit()
                    },
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = categoryColor),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Изменить", fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Postpone button (if available)
                    if (onPostponeTask != null) {
                        OutlinedButton(
                            onClick = {
                                onPostponeTask(task)
                            },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Отложить", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    // Delete button
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onDelete()
                        },
                        modifier = Modifier.weight(1f).height(44.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PriorityHigh),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PriorityHigh.copy(alpha = 0.3f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Удалить", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeToDismissTaskCard(
    task: Task,
    onToggleComplete: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: (() -> Unit)? = null,
    onUpdateTask: ((Task) -> Unit)? = null,
    onPostponeTask: ((Task) -> Unit)? = null,
    allTasks: List<Task> = emptyList(),
    onViewDetails: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { dismissValue ->
            when (dismissValue) {
                SwipeToDismissBoxValue.EndToStart -> {
                    onDelete()
                    true
                }
                SwipeToDismissBoxValue.StartToEnd -> {
                    onToggleComplete()
                    false // Don't explicitly dismiss, just toggle state
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        backgroundContent = {
            val color by androidx.compose.animation.animateColorAsState(
                when (dismissState.targetValue) {
                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                    SwipeToDismissBoxValue.EndToStart -> PriorityHigh.copy(alpha = 0.8f)
                }
            )
            val icon = when (dismissState.targetValue) {
                SwipeToDismissBoxValue.StartToEnd -> Icons.Default.Check
                SwipeToDismissBoxValue.EndToStart -> Icons.Default.Delete
                else -> Icons.Default.Circle
            }
            val alignment = when (dismissState.targetValue) {
                SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                else -> Alignment.CenterEnd
            }
            
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(color)
                    .padding(horizontal = 20.dp),
                contentAlignment = alignment
            ) {
                if (dismissState.targetValue != SwipeToDismissBoxValue.Settled) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .size(28.dp)
                            .scale(if (dismissState.targetValue == SwipeToDismissBoxValue.Settled) 0f else 1f)
                    )
                }
            }
        },
        content = {
            TaskCard(
                task = task,
                onToggleComplete = onToggleComplete,
                onEdit = onEdit,
                onDelete = onDelete,
                onDuplicate = onDuplicate,
                onUpdateTask = onUpdateTask,
                onPostponeTask = onPostponeTask,
                allTasks = allTasks,
                onViewDetails = onViewDetails
            )
        }
    )
}

@Composable
fun CompactTaskCard(
    task: Task,
    onToggleComplete: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onUpdateTask: ((Task) -> Unit)? = null,
    onPostponeTask: ((Task) -> Unit)? = null,
    onViewDetails: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val categoryColor = getCategoryColor(task.category)
    var isCompletedLocal by remember(task.isCompleted) { mutableStateOf(task.isCompleted) }
    val coroutineScope = rememberCoroutineScope()
    var showMenu by remember { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("compact_task_card_${task.id}")
            .shadow(
                elevation = if (isCompletedLocal) 1.dp else 4.dp,
                shape = RoundedCornerShape(24.dp)
            )
            .clickable { onViewDetails?.invoke() },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface // Slate-colored dark background
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            // Header Row: Category Badge + Options Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Category Capsule
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(categoryColor)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Small circular indicator of category color
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(Color(0xFF0A1C24), CircleShape)
                        )
                        Text(
                            text = task.category,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0A1C24)
                            )
                        )
                    }
                }

                // Options "..." button
                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreHoriz,
                            contentDescription = "Опции",
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Редактировать") },
                            onClick = {
                                showMenu = false
                                onEdit()
                            },
                            leadingIcon = { Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp)) }
                        )
                        DropdownMenuItem(
                            text = { Text("Удалить") },
                            onClick = {
                                showMenu = false
                                onDelete()
                            },
                            leadingIcon = { Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Task Title
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    lineHeight = 18.sp
                ),
                color = if (isCompletedLocal) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f) else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Deadline / Срок Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    modifier = Modifier.size(12.dp)
                )
                val deadlineText = if (task.dueDate != null) {
                    val sdf = SimpleDateFormat("dd.MM HH:mm", Locale("ru"))
                    "Deadline: ${sdf.format(Date(task.dueDate))}"
                } else {
                    "Deadline: 12:00."
                }
                Text(
                    text = deadlineText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Subtask Mini-Tracker Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = categoryColor,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "Мини-задачи",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    )
                }

                // Subtask progress indicator (Circular ring)
                val subtaskList = task.getSubtasks()
                val progress = if (subtaskList.isEmpty()) {
                    if (isCompletedLocal) 1f else 0.4f
                } else {
                    subtaskList.count { it.isDone }.toFloat() / subtaskList.size
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(18.dp)
                ) {
                    CircularProgressIndicator(progress = { progress }, 
                        
                        color = categoryColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Action Buttons Row: ✓ Завершить and Отложить
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Complete Button
                Box(
                    modifier = Modifier
                        .weight(1.1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isCompletedLocal) MaterialTheme.colorScheme.surfaceVariant else categoryColor)
                        .clickable {
                            isCompletedLocal = !isCompletedLocal
                            coroutineScope.launch {
                                kotlinx.coroutines.delay(300)
                                onToggleComplete()
                            }
                        }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = if (isCompletedLocal) categoryColor else Color(0xFF0A1C24),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (isCompletedLocal) "Сделано" else "Завершить",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isCompletedLocal) categoryColor else Color(0xFF0A1C24)
                            )
                        )
                    }
                }

                // Postpone Button
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable {
                            if (onPostponeTask != null) {
                                onPostponeTask(task)
                            } else if (onUpdateTask != null) {
                                val newDueDate = (task.dueDate ?: System.currentTimeMillis()) + 86_400_000L
                                onUpdateTask(task.copy(dueDate = newDueDate))
                            }
                        }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Отложить",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }
        }
    }
}

