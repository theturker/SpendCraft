package com.alperen.spendcraft.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.alperen.spendcraft.data.db.AppDatabase
import com.alperen.spendcraft.data.db.DbModule
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Migration zincirinin (1 -> 9) gerçekten çalıştığını doğrular.
 *
 * Yaklaşım: eski sürüm şeması ham SQL ile kurulur, içine veri yazılır, sonra
 * veritabanı Room üzerinden açılır. Room açılışta migration'ları çalıştırıp
 * ortaya çıkan şemayı entity tanımlarıyla karşılaştırdığı için, açılışın
 * hatasız tamamlanması şemanın doğru olduğunun kanıtıdır. Ardından verinin
 * hâlâ yerinde olduğu kontrol edilir.
 *
 * Bu, MigrationTestHelper yerine tercih edildi: eski sürümler için dışa
 * aktarılmış şema JSON'ları yok (exportSchema yeni açıldı), dolayısıyla helper
 * v5/v6/v7 veritabanı oluşturamaz.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val testDbName = "migration-test.db"
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(testDbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(testDbName)
    }

    /**
     * En kritik senaryo: v5'te kalmış bir kullanıcı güncelleme aldığında
     * verisi korunmalı. 5->6 ve 6->7 eksik olduğu ve builder
     * `fallbackToDestructiveMigration()` kullandığı için bu durumda veritabanı
     * sessizce siliniyordu.
     */
    @Test
    fun migratesFromV5ToLatestWithoutLosingData() {
        createV5Database(sharingMembersWithLegacyColumns = false)

        val db = openWithRoom()

        assertEquals("v5'teki işlemler korunmalı", 2, db.countOf("transactions"))
        assertEquals("v5'teki kategoriler korunmalı", 2, db.countOf("categories"))
        assertEquals("v5'teki bütçe korunmalı", 1, db.countOf("budget"))

        db.close()
    }

    /**
     * v5 veritabanı iki farklı yoldan oluşmuş olabilir:
     *  - 4->5 migration'ı ile (sharing_members'ta name/email yok)
     *  - v5 sürümüne temiz kurulum ile (name/email var)
     * 5->6 tablo yeniden kurulumu her ikisini de karşılamalı.
     */
    @Test
    fun migratesFromV5FreshInstallShapeToLatest() {
        createV5Database(sharingMembersWithLegacyColumns = true)

        val db = openWithRoom()

        assertEquals(2, db.countOf("transactions"))
        db.close()
    }

    /** v6'da kalmış kullanıcı: yalnızca 6->7 ve sonrası çalışmalı. */
    @Test
    fun migratesFromV6ToLatest() {
        createV5Database(sharingMembersWithLegacyColumns = false)
        upgradeRawTo6()

        val db = openWithRoom()

        assertEquals(2, db.countOf("transactions"))
        db.close()
    }

    /** 6->7 kategorilere `color` ekler ve bilinen kategorileri renklendirir. */
    @Test
    fun migration6To7BackfillsCategoryColors() {
        createV5Database(sharingMembersWithLegacyColumns = false)
        upgradeRawTo6()

        val db = openWithRoom()

        db.query("SELECT color FROM categories WHERE name = 'Gıda'").use { cursor ->
            assertTrue("Gıda kategorisi bulunmalı", cursor.moveToFirst())
            assertEquals("#FF6347", cursor.getString(0))
        }
        db.query("SELECT color FROM categories WHERE name = 'Kullanıcı Kategorisi'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Bilinmeyen kategori varsayılan renkte kalmalı", "#808080", cursor.getString(0))
        }

        db.close()
    }

    /**
     * 4->5 migration'ı `recurring_rules.lastRunEpoch` kolonunu oluşturmayı
     * atlıyordu; 5->6 bunu onarır.
     */
    @Test
    fun repairsMissingLastRunEpochColumn() {
        createV5Database(sharingMembersWithLegacyColumns = false)

        val db = openWithRoom()

        db.query("PRAGMA table_info(`recurring_rules`)").use { cursor ->
            val names = buildList {
                val nameIndex = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) add(cursor.getString(nameIndex))
            }
            assertTrue("lastRunEpoch eklenmiş olmalı", names.contains("lastRunEpoch"))
        }

        db.close()
    }

    // ------------------------------------------------------------------
    // Yardımcılar
    // ------------------------------------------------------------------

    /**
     * Room ile aç. Şema doğrulaması açılış sırasında koştuğu için, bu çağrının
     * istisna fırlatmaması migration'ların doğru şemayı ürettiği anlamına gelir.
     */
    private fun openWithRoom(): AppDatabase {
        val db = Room.databaseBuilder(context, AppDatabase::class.java, testDbName)
            .addMigrations(*DbModule.ALL_MIGRATIONS)
            .build()
        // Room lazy açılır; doğrulamayı tetiklemek için bağlantıyı zorla.
        db.openHelper.writableDatabase
        return db
    }

    private fun AppDatabase.countOf(table: String): Int =
        query("SELECT COUNT(*) FROM `$table`", null).use { cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }

    private fun withRawDatabase(block: (SQLiteDatabase) -> Unit) {
        val file = context.getDatabasePath(testDbName)
        file.parentFile?.mkdirs()
        val raw = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            block(raw)
        } finally {
            raw.close()
        }
    }

    /** 4->5 migration'ının ürettiği v5 şemasını ham SQL ile kurar ve veri yazar. */
    private fun createV5Database(sharingMembersWithLegacyColumns: Boolean) = withRawDatabase { raw ->
        raw.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `transactions` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `amountMinor` INTEGER NOT NULL,
                `timestampUtcMillis` INTEGER NOT NULL,
                `note` TEXT,
                `categoryId` INTEGER,
                `accountId` INTEGER,
                `isIncome` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        raw.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_timestampUtcMillis` ON `transactions` (`timestampUtcMillis`)")
        raw.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)")
        raw.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_accountId` ON `transactions` (`accountId`)")

        raw.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `categories` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `icon` TEXT
            )
            """.trimIndent()
        )

        raw.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `accounts` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `isDefault` INTEGER NOT NULL DEFAULT 0,
                `type` TEXT NOT NULL DEFAULT 'CASH',
                `currency` TEXT NOT NULL DEFAULT 'TRY',
                `archived` INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        raw.execSQL("CREATE INDEX IF NOT EXISTS `index_accounts_isDefault` ON `accounts` (`isDefault`)")
        raw.execSQL("CREATE INDEX IF NOT EXISTS `index_accounts_archived` ON `accounts` (`archived`)")

        raw.execSQL("CREATE TABLE IF NOT EXISTS `daily_entry` (`dateEpochDay` INTEGER PRIMARY KEY NOT NULL)")
        raw.execSQL("CREATE TABLE IF NOT EXISTS `budget` (`categoryId` TEXT PRIMARY KEY NOT NULL, `monthlyLimitMinor` INTEGER NOT NULL)")
        raw.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `budget_alert` (
                `categoryId` TEXT NOT NULL,
                `level` INTEGER NOT NULL,
                `monthKey` TEXT NOT NULL,
                PRIMARY KEY(`categoryId`, `level`, `monthKey`)
            )
            """.trimIndent()
        )

        // Kasıtlı olarak `lastRunEpoch` YOK: 4->5 migration'ının gerçek çıktısı bu.
        raw.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `recurring_rules` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `templateTransactionId` INTEGER NOT NULL,
                `frequency` TEXT NOT NULL,
                `interval` INTEGER NOT NULL DEFAULT 1,
                `nextRunEpoch` INTEGER NOT NULL,
                `endEpoch` INTEGER,
                `isActive` INTEGER NOT NULL DEFAULT 1
            )
            """.trimIndent()
        )
        raw.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_rules_nextRunEpoch` ON `recurring_rules` (`nextRunEpoch`)")
        raw.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_rules_templateTransactionId` ON `recurring_rules` (`templateTransactionId`)")

        val legacyColumns = if (sharingMembersWithLegacyColumns) "`name` TEXT NOT NULL DEFAULT '', `email` TEXT," else ""
        raw.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `sharing_members` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `householdId` TEXT NOT NULL,
                `userId` TEXT NOT NULL,
                $legacyColumns
                `role` TEXT NOT NULL,
                `invitedAt` INTEGER NOT NULL,
                `joinedAt` INTEGER
            )
            """.trimIndent()
        )
        raw.execSQL("CREATE INDEX IF NOT EXISTS `index_sharing_members_householdId` ON `sharing_members` (`householdId`)")
        raw.execSQL("CREATE INDEX IF NOT EXISTS `index_sharing_members_userId` ON `sharing_members` (`userId`)")

        raw.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `ai_usage` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `userId` TEXT NOT NULL,
                `lastUsedEpoch` INTEGER NOT NULL DEFAULT 0,
                `weeklyQuota` INTEGER NOT NULL DEFAULT 1,
                `usedThisWeek` INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        raw.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_usage_userId` ON `ai_usage` (`userId`)")

        // --- kullanıcı verisi ---
        raw.execSQL("INSERT INTO `accounts` (`name`, `isDefault`, `type`, `currency`, `archived`) VALUES ('Ana Hesap', 1, 'CASH', 'TRY', 0)")
        raw.execSQL("INSERT INTO `categories` (`name`, `icon`) VALUES ('Gıda', 'ic_fork_knife')")
        raw.execSQL("INSERT INTO `categories` (`name`, `icon`) VALUES ('Kullanıcı Kategorisi', 'ic_star_fill')")
        raw.execSQL("INSERT INTO `transactions` (`amountMinor`, `timestampUtcMillis`, `note`, `categoryId`, `accountId`, `isIncome`) VALUES (12550, 1700000000000, 'Market', 1, 1, 0)")
        raw.execSQL("INSERT INTO `transactions` (`amountMinor`, `timestampUtcMillis`, `note`, `categoryId`, `accountId`, `isIncome`) VALUES (500000, 1700100000000, 'Maaş', 1, 1, 1)")
        raw.execSQL("INSERT INTO `budget` (`categoryId`, `monthlyLimitMinor`) VALUES ('Gıda', 300000)")

        raw.version = 5
    }

    /** v5 veritabanını, 5->6'nın yaptığı değişikliklerle elle v6'ya taşır. */
    private fun upgradeRawTo6() = withRawDatabase { raw ->
        raw.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `achievements` (
                `id` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `icon` TEXT NOT NULL,
                `points` INTEGER NOT NULL,
                `category` TEXT NOT NULL,
                `isUnlocked` INTEGER NOT NULL,
                `unlockedAt` INTEGER,
                `progress` INTEGER NOT NULL,
                `maxProgress` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        raw.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `recurring_transactions` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `amount` INTEGER NOT NULL,
                `categoryId` INTEGER NOT NULL,
                `accountId` INTEGER NOT NULL,
                `type` TEXT NOT NULL,
                `frequency` TEXT NOT NULL,
                `startDate` INTEGER NOT NULL,
                `endDate` INTEGER,
                `isActive` INTEGER NOT NULL,
                `lastExecuted` INTEGER,
                `nextExecution` INTEGER NOT NULL,
                `note` TEXT
            )
            """.trimIndent()
        )
        raw.execSQL("DROP INDEX IF EXISTS `index_sharing_members_householdId`")
        raw.execSQL("DROP INDEX IF EXISTS `index_sharing_members_userId`")
        raw.execSQL("DROP TABLE IF EXISTS `sharing_members`")
        raw.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `sharing_members` (
                `id` INTEGER NOT NULL,
                `userId` TEXT NOT NULL,
                `householdId` TEXT NOT NULL,
                `role` TEXT NOT NULL,
                `invitedAt` INTEGER NOT NULL,
                `joinedAt` INTEGER,
                `isActive` INTEGER NOT NULL DEFAULT 1,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        raw.execSQL("ALTER TABLE `recurring_rules` ADD COLUMN `lastRunEpoch` INTEGER")
        raw.version = 6
    }
}
