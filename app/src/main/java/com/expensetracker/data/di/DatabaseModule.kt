package com.expensetracker.data.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.expensetracker.BuildConfig
import com.expensetracker.data.local.ExpenseTrackerDatabase
import com.expensetracker.data.local.dao.BudgetDao
import com.expensetracker.data.local.dao.CategoryDao
import com.expensetracker.data.local.dao.KeywordRuleDao
import com.expensetracker.data.local.dao.NotificationLogDao
import com.expensetracker.data.local.dao.TransactionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ExpenseTrackerDatabase {
        return Room.databaseBuilder(
            context,
            ExpenseTrackerDatabase::class.java,
            "expense_tracker.db"
        )
            .addMigrations(
                ExpenseTrackerDatabase.MIGRATION_1_2,
                ExpenseTrackerDatabase.MIGRATION_2_3,
            )
            .addCallback(SeedCallback)
            .build()
    }

    @Provides
    fun provideTransactionDao(db: ExpenseTrackerDatabase): TransactionDao = db.transactionDao()

    @Provides
    fun provideCategoryDao(db: ExpenseTrackerDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun provideBudgetDao(db: ExpenseTrackerDatabase): BudgetDao = db.budgetDao()

    @Provides
    fun provideKeywordRuleDao(db: ExpenseTrackerDatabase): KeywordRuleDao = db.keywordRuleDao()

    @Provides
    fun provideNotificationLogDao(db: ExpenseTrackerDatabase): NotificationLogDao = db.notificationLogDao()
}

// ---------------------------------------------------------------------------
// Seed callback — runs once when the DB is created for the first time.
// ORDER MATTERS: "Sin categoría" must be the very first category row so that
// SQLite assigns it id = 1. TransactionEntity.categoryId has DEFAULT 1, which
// means deleted-category FK references fall back to this row (SET_DEFAULT).
// ---------------------------------------------------------------------------
private object SeedCallback : RoomDatabase.Callback() {

    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        seedCategories(db)
        seedKeywordRules(db)
        if (BuildConfig.DEBUG) seedDemoTransactions(db)
    }

    // ------------------------------------------------------------------
    // Default categories
    // Row order determines the auto-increment id:
    //   1 → Sin categoría   (MUST be first — fallback for FK SET_DEFAULT)
    //   2 → Comida
    //   3 → Transporte
    //   4 → Supermercado
    //   5 → Entretenimiento
    //   6 → Salud
    //   7 → Servicios
    // ------------------------------------------------------------------
    private val defaultCategories = listOf(
        // name,                icon,                  colorHex,   isDefault
        Triple("Sin categoría", "help_outline",         "#9E9E9E"),
        Triple("Comida",        "restaurant",           "#FF7043"),
        Triple("Transporte",    "directions_car",       "#42A5F5"),
        Triple("Supermercado",  "shopping_cart",        "#66BB6A"),
        Triple("Entretenimiento","movie",               "#AB47BC"),
        Triple("Salud",         "local_hospital",       "#EF5350"),
        Triple("Servicios",     "receipt_long",         "#FFA726")
    )

    private fun seedCategories(db: SupportSQLiteDatabase) {
        defaultCategories.forEach { (name, icon, colorHex) ->
            db.execSQL(
                "INSERT INTO categories (name, icon, colorHex, isDefault) VALUES (?, ?, ?, 1)",
                arrayOf(name, icon, colorHex)
            )
        }
    }

    // ------------------------------------------------------------------
    // Default keyword rules
    // Category name → category id mapping (based on insertion order above):
    //   Transporte      → 3
    //   Supermercado    → 4
    //   Entretenimiento → 5
    //   Salud           → 6
    //   Servicios       → 7
    // ------------------------------------------------------------------
    private val defaultKeywordRules = listOf(
        // keyword        categoryId
        "uber"       to 3L,
        "didi"       to 3L,
        "cabify"     to 3L,
        "walmart"    to 4L,
        "soriana"    to 4L,
        "chedraui"   to 4L,
        "oxxo"       to 4L,
        "netflix"    to 5L,
        "spotify"    to 5L,
        "steam"      to 5L,
        "farmacia"   to 6L,
        "doctor"     to 6L,
        "hospital"   to 6L,
        "cfe"        to 7L,
        "telmex"     to 7L,
        "totalplay"  to 7L
    )

    private fun seedKeywordRules(db: SupportSQLiteDatabase) {
        defaultKeywordRules.forEach { (keyword, categoryId) ->
            db.execSQL(
                "INSERT INTO keyword_rules (keyword, categoryId) VALUES (?, ?)",
                arrayOf(keyword, categoryId)
            )
        }
    }

    // ------------------------------------------------------------------
    // DEBUG-only demo transactions — stripped from release builds.
    // Spread across the last 35 days so all period filters (Week/Month/Year)
    // show at least a few rows.
    // Category ids follow the seed order above (1=Sin categoría … 7=Servicios).
    // ------------------------------------------------------------------
    private fun seedDemoTransactions(db: SupportSQLiteDatabase) {
        val now = System.currentTimeMillis()
        fun daysAgo(d: Int) = now - TimeUnit.DAYS.toMillis(d.toLong())

        // amount, merchant, bankSource, categoryId, daysAgo
        val demos = listOf(
            Demo(349.00,  "UBER",             "BBVA",       3L, 0),
            Demo(87.50,   "OXXO",             "HEY_BANCO",  4L, 1),
            Demo(1234.50, "WALMART",          "BBVA",       4L, 2),
            Demo(199.00,  "NETFLIX",          "HEY_BANCO",  5L, 3),
            Demo(650.00,  "RESTAURANTE TOKS", "BBVA",       2L, 4),
            Demo(45.00,   "DIDI",             "HEY_BANCO",  3L, 5),
            Demo(320.00,  "FARMACIA GUADALAJARA", "BBVA",   6L, 7),
            Demo(2800.00, "SORIANA",          "HEY_BANCO",  4L, 10),
            Demo(129.00,  "SPOTIFY",          "BBVA",       5L, 12),
            Demo(980.00,  "CFE",              "HEY_BANCO",  7L, 14),
            Demo(55.00,   "CABIFY",           "BBVA",       3L, 16),
            Demo(410.00,  "SUSHI BAR",        "HEY_BANCO",  2L, 18),
            Demo(3500.00, "CHEDRAUI",         "BBVA",       4L, 22),
            Demo(299.00,  "STEAM",            "HEY_BANCO",  5L, 25),
            Demo(150.00,  "DOCTOR QUIROZ",    "BBVA",       6L, 30),
            Demo(760.00,  "TELMEX",           "HEY_BANCO",  7L, 33),
        )

        demos.forEach { (amount, merchant, bank, catId, ago) ->
            db.execSQL(
                """INSERT INTO transactions
                   (amount, merchant, bankSource, categoryId, timestamp, rawNotificationText)
                   VALUES (?, ?, ?, ?, ?, ?)""",
                arrayOf(amount, merchant, bank, catId, daysAgo(ago), "demo")
            )
        }
    }

    private data class Demo(
        val amount: Double,
        val merchant: String,
        val bankSource: String,
        val categoryId: Long,
        val daysAgo: Int,
    )
}
