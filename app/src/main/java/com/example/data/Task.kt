package com.example.data

import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.PrimaryKey

enum class TaskPriority(val displayName: String, val level: Int) {
    LOW("Низкий", 0),
    MEDIUM("Средний", 1),
    HIGH("Высокий", 2);

    companion object {
        fun fromLevel(level: Int): TaskPriority {
            return values().find { it.level == level } ?: MEDIUM
        }
    }
}

data class Subtask(
    val title: String,
    val isDone: Boolean = false
)

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val description: String = "",
    val isCompleted: Boolean = false,
    val priorityLevel: Int = TaskPriority.MEDIUM.level,
    val category: String = "Личное",
    val dueDate: Long? = null,
    val isImportant: Boolean = false,
    val isUrgent: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val subtasksRaw: String = "",
    val completedAt: Long? = null,
    val linkedTaskIdsRaw: String = ""
) {
    val priority: TaskPriority
        get() = TaskPriority.fromLevel(priorityLevel)

    @Ignore
    @Transient
    private var _cachedSubtasks: List<Subtask>? = null

    fun getSubtasks(): List<Subtask> {
        _cachedSubtasks?.let { return it }
        val parsed = if (subtasksRaw.isBlank()) emptyList()
        else subtasksRaw.split("\n").filter { it.isNotBlank() }.mapNotNull { line ->
            val parts = line.split(";")
            if (parts.size >= 2) {
                Subtask(parts[0], parts[1].toBoolean())
            } else {
                null
            }
        }
        _cachedSubtasks = parsed
        return parsed
    }

    fun withSubtasks(list: List<Subtask>): Task {
        val raw = list.joinToString("\n") { "${it.title.replace(";", "").replace("\n", "")};${it.isDone}" }
        val t = this.copy(subtasksRaw = raw)
        t._cachedSubtasks = list
        return t
    }

    @Ignore
    @Transient
    private var _cachedLinkedTasks: List<Int>? = null

    fun getLinkedTaskIds(): List<Int> {
        _cachedLinkedTasks?.let { return it }
        val parsed = if (linkedTaskIdsRaw.isBlank()) emptyList()
        else linkedTaskIdsRaw.split(",").mapNotNull { it.trim().toIntOrNull() }
        _cachedLinkedTasks = parsed
        return parsed
    }

    fun withLinkedTasks(ids: List<Int>): Task {
        val t = this.copy(linkedTaskIdsRaw = ids.joinToString(","))
        t._cachedLinkedTasks = ids
        return t
    }
}
