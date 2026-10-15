package com.alperen.spendcraft.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Migration from version 5 to 6
 *
 * Bu migration daha önce hiç yazılmamıştı; DbModule `fallbackToDestructiveMigration()`
 * kullandığı için v5'teki kullanıcıların veritabanı sessizce siliniyordu.
 *
 * v5 -> v6 şema değişiklikleri:
 *  - `achievements` tablosu eklendi
 *  - `recurring_transactions` tablosu eklendi
 *  - `sharing_members` yeniden şekillendi:
 *      * `name` ve `email` kolonları kaldırıldı
 *      * `isActive` kolonu eklendi
 *      * householdId / userId index'leri kaldırıldı
 *  - (onarım) `recurring_rules.lastRunEpoch`, MIGRATION_4_TO_5'te unutulmuştu
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // --- achievements ---------------------------------------------------
        // AchievementEntity: @PrimaryKey (autoGenerate YOK), category enum -> TEXT
        db.execSQL(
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

        // --- recurring_transactions ----------------------------------------
        // v6'da @PrimaryKey, v7'de @PrimaryKey(autoGenerate = true) oldu.
        // AUTOINCREMENT PRAGMA table_info'da görünmediği için Room'un şema
        // doğrulaması ikisini ayırt etmez; doğrudan nihai (v9) haliyle kuruyoruz
        // ki id ataması runtime'da da doğru çalışsın.
        db.execSQL(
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

        // --- sharing_members yeniden kurulumu -------------------------------
        // Kolon seti değiştiği ve index'ler kaldırıldığı için tabloyu yeniden
        // oluşturup veriyi taşıyoruz (SQLite'ta DROP COLUMN yok).
        db.execSQL("DROP INDEX IF EXISTS `index_sharing_members_householdId`")
        db.execSQL("DROP INDEX IF EXISTS `index_sharing_members_userId`")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `sharing_members_new` (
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
        db.execSQL(
            """
            INSERT INTO `sharing_members_new` (`id`, `userId`, `householdId`, `role`, `invitedAt`, `joinedAt`, `isActive`)
            SELECT `id`, `userId`, `householdId`, `role`, `invitedAt`, `joinedAt`, 1 FROM `sharing_members`
            """.trimIndent()
        )
        db.execSQL("DROP TABLE `sharing_members`")
        db.execSQL("ALTER TABLE `sharing_members_new` RENAME TO `sharing_members`")

        // --- onarım: recurring_rules.lastRunEpoch ---------------------------
        // MIGRATION_4_TO_5'in CREATE TABLE'ı bu kolonu atlamıştı; entity'de ise
        // v5'ten beri tanımlı. Kolonu yoksa ekliyoruz (idempotent).
        if (!db.hasColumn("recurring_rules", "lastRunEpoch")) {
            db.execSQL("ALTER TABLE `recurring_rules` ADD COLUMN `lastRunEpoch` INTEGER")
        }
    }
}

/**
 * Bir tabloda kolon var mı? SQLite'ta "ADD COLUMN IF NOT EXISTS" olmadığı için
 * migration'ları idempotent yapmak üzere kullanılıyor.
 */
internal fun SupportSQLiteDatabase.hasColumn(table: String, column: String): Boolean {
    query("PRAGMA table_info(`$table`)").use { cursor ->
        val nameIndex = cursor.getColumnIndex("name")
        if (nameIndex < 0) return false
        while (cursor.moveToNext()) {
            if (cursor.getString(nameIndex) == column) return true
        }
    }
    return false
}
