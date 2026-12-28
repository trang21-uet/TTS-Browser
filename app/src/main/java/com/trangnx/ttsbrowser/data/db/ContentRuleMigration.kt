package com.trangnx.ttsbrowser.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Moves the content regions picked per site (`site_rule`) into `content_rule`. */
internal val SITE_RULES_TO_CONTENT_RULES = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `content_rule` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `scope` TEXT NOT NULL, " +
                "`kind` TEXT NOT NULL, `value` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_content_rule_scope_kind_value` ON `content_rule` (`scope`, `kind`, `value`)")
        db.execSQL("INSERT INTO content_rule (scope, kind, value, createdAt) SELECT host, 'Region', contentSelector, updatedAt FROM site_rule")
        db.execSQL("DROP TABLE site_rule")
    }
}
