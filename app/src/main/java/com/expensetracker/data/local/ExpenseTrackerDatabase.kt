package com.expensetracker.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.expensetracker.data.local.dao.BudgetDao
import com.expensetracker.data.local.dao.CategoryDao
import com.expensetracker.data.local.dao.KeywordRuleDao
import com.expensetracker.data.local.dao.NotificationLogDao
import com.expensetracker.data.local.dao.TransactionDao
import com.expensetracker.data.local.entity.BudgetEntity
import com.expensetracker.data.local.entity.CategoryEntity
import com.expensetracker.data.local.entity.KeywordRuleEntity
import com.expensetracker.data.local.entity.NotificationLogEntity
import com.expensetracker.data.local.entity.TransactionEntity

@Database(
    entities = [
        TransactionEntity::class,
        CategoryEntity::class,
        BudgetEntity::class,
        KeywordRuleEntity::class,
        NotificationLogEntity::class,
    ],
    version = 3,
    exportSchema = false
)
abstract class ExpenseTrackerDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun budgetDao(): BudgetDao
    abstract fun keywordRuleDao(): KeywordRuleDao
    abstract fun notificationLogDao(): NotificationLogDao

    companion object {
        /**
         * v1 → v2: add unique index on (categoryId, periodType) in the budgets table.
         * SQLite does not support ADD INDEX directly; we recreate the table.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Create new table with the unique index
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `budgets_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `categoryId` INTEGER,
                        `limitAmount` REAL NOT NULL,
                        `periodType` TEXT NOT NULL,
                        `startDate` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                // 2. Copy data (keep only the first row per (categoryId, periodType) to avoid
                //    violating the soon-to-be-created unique index)
                db.execSQL(
                    """
                    INSERT INTO `budgets_new` (id, categoryId, limitAmount, periodType, startDate)
                    SELECT id, categoryId, limitAmount, periodType, startDate
                    FROM `budgets`
                    GROUP BY categoryId, periodType
                    """.trimIndent()
                )
                // 3. Drop old table and rename
                db.execSQL("DROP TABLE `budgets`")
                db.execSQL("ALTER TABLE `budgets_new` RENAME TO `budgets`")
                // 4. Create the unique index
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_budgets_categoryId_periodType` ON `budgets` (`categoryId`, `periodType`)"
                )
            }
        }

        /** v2 → v3: add notification_log table for debug tracing. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notification_log` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `packageName` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `detail` TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
