package com.verseler.spendstash

import android.app.Application
import androidx.room.Room
import com.verseler.spendstash.data.BudgetRepositoryImpl
import com.verseler.spendstash.data.local.MIGRATION_1_2
import com.verseler.spendstash.data.local.MIGRATION_2_3
import com.verseler.spendstash.data.local.MIGRATION_3_4
import com.verseler.spendstash.data.local.SpendStashDatabase
import com.verseler.spendstash.domain.BudgetRepository

class SpendStashApplication : Application() {
  val repository: BudgetRepository by lazy {
    BudgetRepositoryImpl(
      Room.databaseBuilder(
        applicationContext,
        SpendStashDatabase::class.java,
        "spendstash.db",
      ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build(),
    )
  }
}
