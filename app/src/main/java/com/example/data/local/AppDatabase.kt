package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ManagerAccountEntity::class,
        BorrowerEntity::class,
        LoanEntity::class,
        LoanPaymentEntity::class,
        ReminderAlertEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun managerAccountDao(): ManagerAccountDao
    abstract fun borrowerDao(): BorrowerDao
    abstract fun loanDao(): LoanDao
    abstract fun loanPaymentDao(): LoanPaymentDao
    abstract fun reminderAlertDao(): ReminderAlertDao
    abstract fun portfolioTransactionDao(): PortfolioTransactionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_borrowers_userId ON borrowers(userId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_loans_userId ON loans(userId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_loans_borrowerId ON loans(borrowerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_loans_userId_status ON loans(userId, status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_payments_userId ON payments(userId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_payments_loanId ON payments(loanId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_payments_borrowerId ON payments(borrowerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_alerts_userId ON alerts(userId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_alerts_loanId ON alerts(loanId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_alerts_borrowerId ON alerts(borrowerId)")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "credigestor_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
