package com.example.data

import kotlinx.coroutines.flow.Flow

class TaskRepository(private val taskDao: TaskDao) {
    val allTasks: Flow<List<Task>> = taskDao.getAllTasks()

    suspend fun insert(task: Task): Long {
        return taskDao.insertTask(task)
    }

    suspend fun update(task: Task) {
        taskDao.updateTask(task)
    }

    suspend fun delete(task: Task) {
        taskDao.deleteTask(task)
    }

    suspend fun deleteById(id: Int) {
        taskDao.deleteTaskById(id)
    }

    suspend fun deleteAllTasks() {
        taskDao.deleteAllTasks()
    }

    suspend fun deleteGamificationProfile() {
        taskDao.deleteGamificationProfile()
    }

    // --- Gamification Repository Methods ---

    val gamificationProfile: Flow<GamificationProfile?> = taskDao.getGamificationProfile()

    suspend fun updateProfile(profile: GamificationProfile) {
        taskDao.insertOrUpdateProfile(profile)
    }
}
