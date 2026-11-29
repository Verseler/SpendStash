package com.verseler.spendstash.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
  override fun migrate(db: SupportSQLiteDatabase) {
    db.execSQL("UPDATE budgets SET actualSalary = COALESCE(actualSalary, expectedSalary)")
    db.execSQL("UPDATE budget_lines SET expected = COALESCE(actual, expected)")
  }
}
