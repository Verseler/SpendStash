package com.verseler.spendstash.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
  override fun migrate(db: SupportSQLiteDatabase) {
    db.execSQL("UPDATE budgets SET actualSalary = COALESCE(actualSalary, expectedSalary)")
    db.execSQL("UPDATE budget_lines SET expected = COALESCE(actual, expected)")
  }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
  override fun migrate(db: SupportSQLiteDatabase) {
    db.execSQL("ALTER TABLE budgets ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
    db.execSQL(
      """
      UPDATE budgets SET sortOrder = (
        SELECT COUNT(*) FROM budgets AS newer
        WHERE newer.startEpochDay > budgets.startEpochDay
          OR (newer.startEpochDay = budgets.startEpochDay AND newer.createdAt > budgets.createdAt)
          OR (newer.startEpochDay = budgets.startEpochDay AND newer.createdAt = budgets.createdAt AND newer.id < budgets.id)
      )
      """.trimIndent(),
    )
  }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
  override fun migrate(db: SupportSQLiteDatabase) {
    db.execSQL("ALTER TABLE places ADD COLUMN color INTEGER NOT NULL DEFAULT 0")
    db.execSQL(
      """
      UPDATE places SET color = (
        SELECT COUNT(*) FROM places AS earlier
        WHERE earlier.sortOrder < places.sortOrder
          OR (earlier.sortOrder = places.sortOrder AND earlier.id < places.id)
      ) % 8
      """.trimIndent(),
    )
  }
}
