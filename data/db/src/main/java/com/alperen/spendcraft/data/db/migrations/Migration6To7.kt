package com.alperen.spendcraft.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Migration from version 6 to 7
 *
 * Bu migration da daha önce yazılmamıştı (bkz. [MIGRATION_5_6]).
 *
 * v6 -> v7 şema değişiklikleri:
 *  - `categories.color` kolonu eklendi (TEXT NOT NULL)
 *  - `recurring_transactions.id` @PrimaryKey -> @PrimaryKey(autoGenerate = true)
 *    oldu. AUTOINCREMENT `PRAGMA table_info` üzerinden görünmediği için Room'un
 *    şema doğrulamasını etkilemez ve MIGRATION_5_6 tabloyu zaten AUTOINCREMENT
 *    ile kuruyor; burada ek bir işlem gerekmiyor.
 */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        if (!db.hasColumn("categories", "color")) {
            db.execSQL(
                "ALTER TABLE `categories` ADD COLUMN `color` TEXT NOT NULL DEFAULT '$DEFAULT_CATEGORY_COLOR'"
            )
        }

        // Varsayılan kategorileri gri bırakmak yerine, uygulamanın seed renkleriyle
        // eşleştir. Kullanıcının kendi eklediği kategoriler varsayılan renkte kalır.
        DEFAULT_CATEGORY_COLORS.forEach { (name, color) ->
            db.execSQL(
                "UPDATE `categories` SET `color` = ? WHERE `name` = ? AND `color` = ?",
                arrayOf(color, name, DEFAULT_CATEGORY_COLOR)
            )
        }
    }
}

private const val DEFAULT_CATEGORY_COLOR = "#808080"

/**
 * DbModule'daki seed listesiyle aynı renkler; mevcut kullanıcıların kategorileri
 * yeni kurulumlarla aynı görünsün diye.
 */
private val DEFAULT_CATEGORY_COLORS = listOf(
    "Gıda" to "#FF6347",
    "Ulaşım" to "#4682B4",
    "Fatura" to "#DAA520",
    "Eğlence" to "#9370DB",
    "Alışveriş" to "#3CB371",
    "Sağlık" to "#FF69B4",
    "Eğitim" to "#8B4513",
    "Kredi" to "#DC143C",
    "Maaş" to "#008000",
    "Kira" to "#32CD32",
    "Prim" to "#FFD700",
    "Yatırım" to "#4169E1",
    "İkramiye" to "#FFA500",
    "Serbest Çalışma" to "#9370DB",
    "Kira Geliri" to "#20B2AA"
)
