package com.verseler.spendstash.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
  entities = [BudgetEntity::class, GroupEntity::class, LineEntity::class, PlaceEntity::class],
  version = 3,
  exportSchema = false,
)
abstract class SpendStashDatabase : RoomDatabase() {
  abstract fun budgetDao(): BudgetDao
}
