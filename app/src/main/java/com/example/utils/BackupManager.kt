package com.example.utils

import android.content.Context
import android.util.Log
import com.example.data.GamificationProfile
import com.example.data.Task
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class BackupManager(private val context: Context) {
    private val backupFile: File
        get() = File(context.filesDir, "backup_data.json")

    fun getBackupJsonString(tasks: List<Task>, profile: GamificationProfile): String {
        val root = JSONObject()
        // Serialize Tasks
        val tasksArray = JSONArray()
        for (task in tasks) {
            val taskObj = JSONObject()
            taskObj.put("id", task.id)
            taskObj.put("title", task.title)
            taskObj.put("description", task.description)
            taskObj.put("isCompleted", task.isCompleted)
            taskObj.put("priorityLevel", task.priorityLevel)
            taskObj.put("category", task.category)
            if (task.dueDate != null) {
                taskObj.put("dueDate", task.dueDate)
            } else {
                taskObj.put("dueDate", JSONObject.NULL)
            }
            taskObj.put("isImportant", task.isImportant)
            taskObj.put("isUrgent", task.isUrgent)
            taskObj.put("createdAt", task.createdAt)
            taskObj.put("subtasksRaw", task.subtasksRaw)
            if (task.completedAt != null) {
                taskObj.put("completedAt", task.completedAt)
            } else {
                taskObj.put("completedAt", JSONObject.NULL)
            }
            taskObj.put("linkedTaskIdsRaw", task.linkedTaskIdsRaw)
            tasksArray.put(taskObj)
        }
        root.put("tasks", tasksArray)

        // Serialize Profile
        val profileObj = JSONObject()
        profileObj.put("id", profile.id)
        profileObj.put("currentXp", profile.currentXp)
        profileObj.put("totalXp", profile.totalXp)
        profileObj.put("level", profile.level)
        profileObj.put("unlockedThemes", profile.unlockedThemes)
        profileObj.put("activeTheme", profile.activeTheme)
        profileObj.put("investedAmount", profile.investedAmount)
        profileObj.put("investmentStartTime", profile.investmentStartTime)
        profileObj.put("investmentDurationMs", profile.investmentDurationMs)
        profileObj.put("tasksCompletedSinceInvestment", profile.tasksCompletedSinceInvestment)
        profileObj.put("tasksRequiredForInvestment", profile.tasksRequiredForInvestment)
        profileObj.put("boostMultiplier", profile.boostMultiplier.toDouble())
        profileObj.put("boostExpiresAt", profile.boostExpiresAt)
        profileObj.put("focusModeActive", profile.focusModeActive)
        profileObj.put("streakCount", profile.streakCount)
        profileObj.put("lastActiveDate", profile.lastActiveDate)
        profileObj.put("dailyTaskAddedCount", profile.dailyTaskAddedCount)
        profileObj.put("lastTaskAddedDate", profile.lastTaskAddedDate)
        profileObj.put("dailyTaskCompletedCount", profile.dailyTaskCompletedCount)
        profileObj.put("dailyXpEarned", profile.dailyXpEarned)
        profileObj.put("lastTaskCompletedDate", profile.lastTaskCompletedDate)
        
        root.put("profile", profileObj)
        return root.toString()
    }

    fun parseBackupJsonString(content: String): Pair<List<Task>, GamificationProfile?>? {
        try {
            if (content.isBlank()) return null
            val root = JSONObject(content)
            
            // Deserialize Tasks
            val tasks = mutableListOf<Task>()
            val tasksArray = root.optJSONArray("tasks")
            if (tasksArray != null) {
                for (i in 0 until tasksArray.length()) {
                    val obj = tasksArray.getJSONObject(i)
                    tasks.add(
                        Task(
                            id = obj.optInt("id", 0),
                            title = obj.getString("title"),
                            description = obj.optString("description", ""),
                            isCompleted = obj.optBoolean("isCompleted", false),
                            priorityLevel = obj.optInt("priorityLevel", 1),
                            category = obj.optString("category", "Личное"),
                            dueDate = if (obj.isNull("dueDate")) null else obj.optLong("dueDate"),
                            isImportant = obj.optBoolean("isImportant", false),
                            isUrgent = obj.optBoolean("isUrgent", false),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            subtasksRaw = obj.optString("subtasksRaw", ""),
                            completedAt = if (obj.isNull("completedAt")) null else obj.optLong("completedAt"),
                            linkedTaskIdsRaw = obj.optString("linkedTaskIdsRaw", "")
                        )
                    )
                }
            }

            // Deserialize Profile
            var profile: GamificationProfile? = null
            val profileObj = root.optJSONObject("profile")
            if (profileObj != null) {
                profile = GamificationProfile(
                    id = profileObj.optInt("id", 1),
                    currentXp = profileObj.optInt("currentXp", 0),
                    totalXp = profileObj.optInt("totalXp", 0),
                    level = profileObj.optInt("level", 1),
                    unlockedThemes = profileObj.optString("unlockedThemes", "default"),
                    activeTheme = profileObj.optString("activeTheme", "default"),
                    investedAmount = profileObj.optInt("investedAmount", 0),
                    investmentStartTime = profileObj.optLong("investmentStartTime", 0L),
                    investmentDurationMs = profileObj.optLong("investmentDurationMs", 0L),
                    tasksCompletedSinceInvestment = profileObj.optInt("tasksCompletedSinceInvestment", 0),
                    tasksRequiredForInvestment = profileObj.optInt("tasksRequiredForInvestment", 0),
                    boostMultiplier = profileObj.optDouble("boostMultiplier", 1.0).toFloat(),
                    boostExpiresAt = profileObj.optLong("boostExpiresAt", 0L),
                    focusModeActive = profileObj.optBoolean("focusModeActive", false),
                    streakCount = profileObj.optInt("streakCount", 0),
                    lastActiveDate = profileObj.optLong("lastActiveDate", 0L),
                    dailyTaskAddedCount = profileObj.optInt("dailyTaskAddedCount", 0),
                    lastTaskAddedDate = profileObj.optLong("lastTaskAddedDate", 0L),
                    dailyTaskCompletedCount = profileObj.optInt("dailyTaskCompletedCount", 0),
                    dailyXpEarned = profileObj.optInt("dailyXpEarned", 0),
                    lastTaskCompletedDate = profileObj.optLong("lastTaskCompletedDate", 0L)
                )
            }
            return Pair(tasks, profile)
        } catch (e: Exception) {
            Log.e("BackupManager", "Error parsing backup JSON", e)
            return null
        }
    }

    fun saveBackup(tasks: List<Task>, profile: GamificationProfile) {
        try {
            val jsonStr = getBackupJsonString(tasks, profile)
            backupFile.writeText(jsonStr)
            Log.d("BackupManager", "Successfully wrote backup containing ${tasks.size} tasks")
        } catch (e: Exception) {
            Log.e("BackupManager", "Error saving backup", e)
        }
    }

    fun loadBackup(): Pair<List<Task>, GamificationProfile?>? {
        try {
            if (!backupFile.exists()) return null
            val content = backupFile.readText()
            return parseBackupJsonString(content)
        } catch (e: Exception) {
            Log.e("BackupManager", "Error loading backup", e)
            return null
        }
    }

    fun deleteBackup() {
        try {
            if (backupFile.exists()) {
                backupFile.delete()
                Log.d("BackupManager", "Successfully deleted backup file")
            }
        } catch (e: Exception) {
            Log.e("BackupManager", "Error deleting backup", e)
        }
    }
}
