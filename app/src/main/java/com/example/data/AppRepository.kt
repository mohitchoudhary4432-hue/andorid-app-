package com.example.data

import kotlinx.coroutines.flow.Flow

class AppRepository(private val appDao: AppDao) {
    val allContracts: Flow<List<DisciplineContract>> = appDao.getAllContracts()
    val allTransactions: Flow<List<TransactionRecord>> = appDao.getAllTransactions()
    val allBudgets: Flow<List<BudgetConfig>> = appDao.getAllBudgets()
    val allHabits: Flow<List<HabitRecord>> = appDao.getAllHabits()
    val allGoals: Flow<List<GoalItem>> = appDao.getAllGoals()
    val allFocusSessions: Flow<List<FocusSession>> = appDao.getAllFocusSessions()
    val allScreenTimeLogs: Flow<List<ScreenTimeLog>> = appDao.getAllScreenTimeLogs()
    val allAuditLogs: Flow<List<SecurityAuditLog>> = appDao.getAllAuditLogs()

    // Contract operations
    suspend fun insertContract(contract: DisciplineContract) = appDao.insertContract(contract)
    suspend fun updateContract(contract: DisciplineContract) = appDao.updateContract(contract)
    suspend fun deleteContract(contract: DisciplineContract) = appDao.deleteContract(contract)

    // Transaction operations
    suspend fun insertTransaction(transaction: TransactionRecord) = appDao.insertTransaction(transaction)
    suspend fun deleteTransaction(transaction: TransactionRecord) = appDao.deleteTransaction(transaction)

    // Budget operations
    suspend fun insertBudget(budget: BudgetConfig) = appDao.insertBudget(budget)
    suspend fun updateBudget(budget: BudgetConfig) = appDao.updateBudget(budget)
    suspend fun deleteBudget(budget: BudgetConfig) = appDao.deleteBudget(budget)

    // Habit operations
    suspend fun insertHabit(habit: HabitRecord) = appDao.insertHabit(habit)
    suspend fun updateHabit(habit: HabitRecord) = appDao.updateHabit(habit)
    suspend fun deleteHabit(habit: HabitRecord) = appDao.deleteHabit(habit)

    // Goal operations
    suspend fun insertGoal(goal: GoalItem) = appDao.insertGoal(goal)
    suspend fun updateGoal(goal: GoalItem) = appDao.updateGoal(goal)
    suspend fun deleteGoal(goal: GoalItem) = appDao.deleteGoal(goal)

    // Focus Session operations
    suspend fun insertFocusSession(session: FocusSession) = appDao.insertFocusSession(session)

    // Screen Time operations
    suspend fun insertScreenTimeLog(log: ScreenTimeLog) = appDao.insertScreenTimeLog(log)
    suspend fun clearScreenTimeLogs() = appDao.clearScreenTimeLogs()

    // Security operations
    suspend fun insertAuditLog(log: SecurityAuditLog) = appDao.insertAuditLog(log)

    // App Classification operations
    val allClassifications: Flow<List<AppClassification>> = appDao.getAllClassifications()
    suspend fun insertClassification(classification: AppClassification) = appDao.insertClassification(classification)
    suspend fun insertClassifications(classifications: List<AppClassification>) = appDao.insertClassifications(classifications)
    suspend fun clearClassifications() = appDao.clearClassifications()
}
