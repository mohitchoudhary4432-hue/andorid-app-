package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "discipline_contracts")
data class DisciplineContract(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val description: String,
    val startDate: Long,
    val endDate: Long,
    val isLocked: Boolean,
    val tamperAttempts: Int = 0,
    val emergencyUnlocks: Int = 0,
    val termsAndRestrictions: String
)

@Entity(tableName = "transaction_records")
data class TransactionRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val type: String, // "INCOME" or "EXPENSE"
    val category: String, // e.g. "Salary", "Food", "Entertainment", "Education"
    val amount: Double,
    val timestamp: Long,
    val note: String
)

@Entity(tableName = "budget_configs")
data class BudgetConfig(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val category: String,
    val limitAmount: Double,
    val spentAmount: Double = 0.0,
    val period: String = "MONTHLY" // "MONTHLY" or "ANNUAL"
)

@Entity(tableName = "habit_records")
data class HabitRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val streak: Int = 0,
    val lastCompleted: Long = 0L,
    val category: String // "Focus", "Health", "Study", "Finance"
)

@Entity(tableName = "goal_items")
data class GoalItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val targetPercentage: Double = 0.0,
    val completed: Boolean = false,
    val period: String // "DAILY", "WEEKLY", "MONTHLY"
)

@Entity(tableName = "focus_sessions")
data class FocusSession(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long,
    val durationMinutes: Int,
    val focusScore: Int,
    val mode: String // "DEEP WORK", "STUDY", "WORK", "EXAM"
)

@Entity(tableName = "screen_time_logs")
data class ScreenTimeLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val appName: String,
    val packageName: String,
    val category: String, // "Gaming", "Social Media", "Productivity", "AI", "Finance"
    val usageTimeSeconds: Long,
    val timestamp: Long
)

@Entity(tableName = "security_audit_logs")
data class SecurityAuditLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long,
    val eventType: String, // "TAMPER_DETECTED", "LOCK_ENFORCED", "PASSWORD_CHANGE", "SMS_PARSED"
    val details: String
)

@Entity(tableName = "app_classifications")
data class AppClassification(
    @PrimaryKey val packageName: String,
    val appName: String,
    val category: String, // "Productivity", "AI Tools", "Communication", "Social Media", "Entertainment", "Gaming", "Finance", "Education", "Other"
    val confidence: Double = 1.0,
    val timestamp: Long = System.currentTimeMillis(),
    val isRestricted: Boolean = false
)

