package com.verseler.spendstash.domain

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface BudgetRepository {
  fun observeBudgets(): Flow<List<Budget>>

  fun observeBudget(id: String): Flow<Budget?>

  fun observePlaces(): Flow<List<Place>>

  suspend fun createBudget(
    title: String,
    period: Period,
    expectedSalary: Long,
    expenseGroup: String,
    savingsGroup: String,
  ): String

  suspend fun updateTitle(id: String, title: String)

  suspend fun updateExpectedSalary(id: String, amount: Long)

  suspend fun updateActualSalary(id: String, amount: Long?)

  suspend fun updateReleased(id: String, day: LocalDate?)

  suspend fun deleteBudget(id: String)

  suspend fun addGroup(budgetId: String, name: String)

  suspend fun renameGroup(id: String, name: String)

  suspend fun deleteGroup(id: String)

  suspend fun addLine(budgetId: String, groupId: String, line: LineWrite)

  suspend fun updateLine(id: String, line: LineWrite)

  suspend fun deleteLine(id: String)

  suspend fun addPlace(name: String): String?

  suspend fun renamePlace(id: String, name: String): Boolean

  suspend fun deletePlace(id: String): Boolean
}
