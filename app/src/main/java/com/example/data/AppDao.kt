package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // --- Discipline Contracts ---
    @Query("SELECT * FROM discipline_contracts ORDER BY startDate DESC")
    fun getAllContracts(): Flow<List<DisciplineContract>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContract(contract: DisciplineContract): Long

    @Update
    suspend fun updateContract(contract: DisciplineContract)

    @Delete
    suspend fun deleteContract(contract: DisciplineContract)

    // --- Transactions (Personal Ledger) ---
    @Query("SELECT * FROM transaction_records ORDER BY timestamp DESC")
    fun getAllTransactions(): Flow<List<TransactionRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionRecord): Long

    @Delete
    suspend fun deleteTransaction(transaction: TransactionRecord)

    // --- Budgets ---
    @Query("SELECT * FROM budget_configs")
    fun getAllBudgets(): Flow<List<BudgetConfig>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudget(budget: BudgetConfig): Long

    @Update
    suspend fun updateBudget(budget: BudgetConfig)

    @Delete
    suspend fun deleteBudget(budget: BudgetConfig)

    // --- Habits ---
    @Query("SELECT * FROM habit_records")
    fun getAllHabits(): Flow<List<HabitRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabit(habit: HabitRecord): Long

    @Update
    suspend fun updateHabit(habit: HabitRecord)

    @Delete
    suspend fun deleteHabit(habit: HabitRecord)

    // --- Goals ---
    @Query("SELECT * FROM goal_items")
    fun getAllGoals(): Flow<List<GoalItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: GoalItem): Long

    @Update
    suspend fun updateGoal(goal: GoalItem)

    @Delete
    suspend fun deleteGoal(goal: GoalItem)

    // --- Focus Sessions ---
    @Query("SELECT * FROM focus_sessions ORDER BY timestamp DESC")
    fun getAllFocusSessions(): Flow<List<FocusSession>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFocusSession(session: FocusSession): Long

    // --- Screen Time Logs ---
    @Query("SELECT * FROM screen_time_logs ORDER BY timestamp DESC")
    fun getAllScreenTimeLogs(): Flow<List<ScreenTimeLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScreenTimeLog(log: ScreenTimeLog): Long

    @Query("DELETE FROM screen_time_logs")
    suspend fun clearScreenTimeLogs()

    // --- Security Audit Logs ---
    @Query("SELECT * FROM security_audit_logs ORDER BY timestamp DESC")
    fun getAllAuditLogs(): Flow<List<SecurityAuditLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: SecurityAuditLog)

    // --- App Classifications ---
    @Query("SELECT * FROM app_classifications ORDER BY appName ASC")
    fun getAllClassifications(): Flow<List<AppClassification>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClassification(classification: AppClassification): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClassifications(classifications: List<AppClassification>)

    @Query("DELETE FROM app_classifications")
    suspend fun clearClassifications()
}
