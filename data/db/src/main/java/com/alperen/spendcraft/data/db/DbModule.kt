package com.alperen.spendcraft.data.db

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.alperen.spendcraft.data.db.dao.AccountDao
import com.alperen.spendcraft.data.db.dao.AchievementDao
import com.alperen.spendcraft.data.db.dao.AIUsageDao
import com.alperen.spendcraft.data.db.dao.BudgetAlertDao
import com.alperen.spendcraft.data.db.dao.BudgetDao
import com.alperen.spendcraft.data.db.dao.CategoryDao
import com.alperen.spendcraft.data.db.dao.DailyEntryDao
import com.alperen.spendcraft.data.db.dao.RecurringRuleDao
import com.alperen.spendcraft.data.db.dao.RecurringTransactionDao
import com.alperen.spendcraft.data.db.dao.SharingMemberDao
import com.alperen.spendcraft.data.db.dao.TxDao
import com.alperen.spendcraft.data.db.migrations.MIGRATION_4_TO_5
import com.alperen.spendcraft.data.db.migrations.MIGRATION_5_6
import com.alperen.spendcraft.data.db.migrations.MIGRATION_6_7
import com.alperen.spendcraft.data.db.migrations.MIGRATION_7_8
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DbModule {

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Create accounts table
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `accounts` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT NOT NULL,
                    `isDefault` INTEGER NOT NULL DEFAULT 0
                )
            """)

            // Insert default account
            db.execSQL("INSERT INTO accounts (name, isDefault) VALUES ('Ana Hesap', 1)")

            // Add accountId column to transactions table
            db.execSQL("ALTER TABLE transactions ADD COLUMN accountId INTEGER")

            // Create index for accountId
            db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_accountId ON transactions (accountId)")

            // Set all existing transactions to default account
            db.execSQL("UPDATE transactions SET accountId = 1")
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Create daily_entry table
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `daily_entry` (
                    `dateEpochDay` INTEGER PRIMARY KEY NOT NULL
                )
            """)
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Create budget table
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `budget` (
                    `categoryId` TEXT PRIMARY KEY NOT NULL,
                    `monthlyLimitMinor` INTEGER NOT NULL
                )
            """)

            // Create budget_alert table
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `budget_alert` (
                    `categoryId` TEXT NOT NULL,
                    `level` INTEGER NOT NULL,
                    `monthKey` TEXT NOT NULL,
                    PRIMARY KEY(`categoryId`, `level`, `monthKey`)
                )
            """)
        }
    }

    // Migration to add default income categories if missing
    val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Check if income categories exist
            val cursor = db.query("SELECT COUNT(*) FROM categories WHERE isIncome = 1")
            cursor.moveToFirst()
            val incomeCount = cursor.getInt(0)
            cursor.close()

            // If no income categories, add default ones
            if (incomeCount == 0) {
                INCOME_CATEGORY_SEED.forEach { (name, color, icon) ->
                    db.execSQL(
                        "INSERT INTO categories (name, color, icon, isIncome) VALUES (?, ?, ?, 1)",
                        arrayOf(name, color, icon)
                    )
                }
            }
        }
    }

    /**
     * Tam migration zinciri: 1 -> 9.
     *
     * Zincirde boşluk bırakılmamalı. Daha önce 5->6 ve 6->7 eksikti ve builder
     * `fallbackToDestructiveMigration()` kullandığı için eksik adıma denk gelen
     * kullanıcıların veritabanı uyarısız siliniyordu. Fallback kaldırıldı:
     * artık eksik bir adım sessiz veri kaybı yerine açık bir hata verir.
     */
    val ALL_MIGRATIONS: Array<Migration> = arrayOf(
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_TO_5,
        MIGRATION_5_6,
        MIGRATION_6_7,
        MIGRATION_7_8,
        MIGRATION_8_9
    )

    @Provides
    @Singleton
    fun provideDb(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(context, AppDatabase::class.java, "spendcraft.db")
            .addMigrations(*ALL_MIGRATIONS)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    seedDefaults(db)
                }
            })
            .build()
    }

    /**
     * İlk kurulumda varsayılan hesap ve kategorileri yazar.
     *
     * Room'un verdiği [SupportSQLiteDatabase] üzerinden, oluşturma transaction'ının
     * içinde çalışır. (Önceden burada aynı dosyaya ikinci bir Room instance'ı
     * açılıp arka planda yazılıyordu; bu hem yarış durumu hem de kilitlenme
     * riskiydi ve seed'in ilk okumadan önce bitmesi garanti değildi.)
     */
    private fun seedDefaults(db: SupportSQLiteDatabase) {
        db.execSQL(
            "INSERT INTO accounts (name, type, currency, isDefault, archived) VALUES (?, ?, ?, 1, 0)",
            arrayOf("Ana Hesap", "CASH", "TRY")
        )

        EXPENSE_CATEGORY_SEED.forEach { (name, color, icon) ->
            db.execSQL(
                "INSERT INTO categories (name, color, icon, isIncome) VALUES (?, ?, ?, 0)",
                arrayOf(name, color, icon)
            )
        }
        INCOME_CATEGORY_SEED.forEach { (name, color, icon) ->
            db.execSQL(
                "INSERT INTO categories (name, color, icon, isIncome) VALUES (?, ?, ?, 1)",
                arrayOf(name, color, icon)
            )
        }
    }

    // iOS CoreDataStack.swift:147-167 ile birebir aynı sıra/renk/ikon
    private val EXPENSE_CATEGORY_SEED = listOf(
        Triple("Gıda", "#FF6347", "ic_fork_knife"),
        Triple("Ulaşım", "#4682B4", "ic_car_fill"),
        Triple("Fatura", "#DAA520", "ic_doc_text_fill"),
        Triple("Eğlence", "#9370DB", "ic_gamecontroller_fill"),
        Triple("Alışveriş", "#3CB371", "ic_cart_fill"),
        Triple("Sağlık", "#FF69B4", "ic_heart_fill"),
        Triple("Eğitim", "#8B4513", "ic_book_closed_fill"),
        Triple("Kredi", "#DC143C", "ic_creditcard_fill"),
        Triple("Diğer Gider", "#808080", "ic_ellipsis_circle_fill")
    )

    private val INCOME_CATEGORY_SEED = listOf(
        Triple("Maaş", "#008000", "ic_banknote"),
        Triple("Kira", "#32CD32", "ic_house_fill"),
        Triple("Prim", "#FFD700", "ic_star_fill"),
        Triple("Yatırım", "#4169E1", "ic_chart_line_uptrend"),
        Triple("İkramiye", "#FFA500", "ic_gift_fill"),
        Triple("Serbest Çalışma", "#9370DB", "ic_briefcase_fill"),
        Triple("Kira Geliri", "#20B2AA", "ic_building_2_fill"),
        Triple("Diğer Gelir", "#808080", "ic_ellipsis_circle_fill")
    )

    @Provides
    fun provideTxDao(db: AppDatabase): TxDao = db.txDao()

    @Provides
    fun provideCategoryDao(db: AppDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun provideAccountDao(db: AppDatabase): AccountDao = db.accountDao()

    @Provides
    fun provideDailyEntryDao(db: AppDatabase): DailyEntryDao = db.dailyEntryDao()

    @Provides
    fun provideBudgetDao(db: AppDatabase): BudgetDao = db.budgetDao()

    @Provides
    fun provideBudgetAlertDao(db: AppDatabase): BudgetAlertDao = db.budgetAlertDao()

    @Provides
    fun provideRecurringRuleDao(db: AppDatabase): RecurringRuleDao = db.recurringRuleDao()

    @Provides
    fun provideSharingMemberDao(db: AppDatabase): SharingMemberDao = db.sharingMemberDao()

    @Provides
    fun provideAIUsageDao(db: AppDatabase): AIUsageDao = db.aiUsageDao()

    @Provides
    fun provideAchievementDao(db: AppDatabase): AchievementDao = db.achievementDao()

    @Provides
    fun provideRecurringTransactionDao(db: AppDatabase): RecurringTransactionDao = db.recurringTransactionDao()
}
