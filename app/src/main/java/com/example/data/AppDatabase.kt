package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        DisciplineContract::class,
        TransactionRecord::class,
        BudgetConfig::class,
        HabitRecord::class,
        GoalItem::class,
        FocusSession::class,
        ScreenTimeLog::class,
        SecurityAuditLog::class,
        AppClassification::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appDao(): AppDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context, scope: CoroutineScope): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "aegis_secure_database"
                )
                .fallbackToDestructiveMigration()
                .addCallback(DatabaseCallback(scope))
                .build()
                INSTANCE = instance
                instance
            }
        }
    }

    private class DatabaseCallback(
        private val scope: CoroutineScope
    ) : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            INSTANCE?.let { database ->
                scope.launch(Dispatchers.IO) {
                    val dao = database.appDao()
                    seedDatabase(dao)
                }
            }
        }

        private suspend fun seedDatabase(dao: AppDao) {
            val now = System.currentTimeMillis()
            dao.insertAuditLog(
                SecurityAuditLog(
                    timestamp = now,
                    eventType = "SYSTEM_INITIALIZATION",
                    details = "Aegis Secure Core initialized. 100% real-time data tracking active."
                )
            )
        }
    }
}
