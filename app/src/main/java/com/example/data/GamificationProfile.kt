package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "gamification_profile")
data class GamificationProfile(
    @PrimaryKey val id: Int = 1,
    val currentXp: Int = 0,
    val totalXp: Int = 0,
    val level: Int = 1,
    val unlockedThemes: String = "default",
    val activeTheme: String = "default",
    
    // Investment system
    val investedAmount: Int = 0,
    val investmentStartTime: Long = 0L,
    val investmentDurationMs: Long = 0L,
    val tasksCompletedSinceInvestment: Int = 0,
    val tasksRequiredForInvestment: Int = 0,
    
    // Tactical boosts
    val boostMultiplier: Float = 1.0f,
    val boostExpiresAt: Long = 0L,
    val focusModeActive: Boolean = false,
    
    // Streaks & anti-abuse checks
    val streakCount: Int = 0,
    val lastActiveDate: Long = 0L,
    val dailyTaskAddedCount: Int = 0,
    val lastTaskAddedDate: Long = 0L,
    val dailyTaskCompletedCount: Int = 0,
    val dailyXpEarned: Int = 0,
    val lastTaskCompletedDate: Long = 0L
) {
    fun isThemeUnlocked(themeName: String): Boolean {
        return unlockedThemes.split(",").contains(themeName)
    }

    fun isBoostActive(): Boolean {
        return boostMultiplier > 1.0f && boostExpiresAt > System.currentTimeMillis()
    }

    fun isInvestmentActive(): Boolean {
        return investedAmount > 0 && investmentStartTime > 0L
    }
}
