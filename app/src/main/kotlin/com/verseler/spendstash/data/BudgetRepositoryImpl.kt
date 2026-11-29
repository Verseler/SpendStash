package com.verseler.spendstash.data

import com.verseler.spendstash.data.local.BudgetAggregate
import com.verseler.spendstash.data.local.BudgetEntity
import com.verseler.spendstash.data.local.GroupEntity
import com.verseler.spendstash.data.local.LineEntity
import com.verseler.spendstash.data.local.PlaceEntity
import androidx.room.withTransaction
import com.verseler.spendstash.data.local.SpendStashDatabase
import com.verseler.spendstash.domain.Budget
import com.verseler.spendstash.domain.BudgetRepository
import com.verseler.spendstash.domain.LineWrite
import com.verseler.spendstash.domain.Period
import com.verseler.spendstash.domain.Place
import com.verseler.spendstash.domain.PlaceIds
import com.verseler.spendstash.domain.normalizedFund
import com.verseler.spendstash.domain.toTemplate
import com.verseler.spendstash.domain.withBroughtForward
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.util.UUID

class BudgetRepositoryImpl(
  private val database: SpendStashDatabase,
) : BudgetRepository {
  private val dao = database.budgetDao()
  private val seedMutex = Mutex()

  override fun observeBudgets(): Flow<List<Budget>> = flow {
    ensurePlaces()
    combine(dao.observeBudgets(), dao.observePlaces()) { budgets, places ->
      assemble(budgets, places)
    }.collect { emit(it) }
  }

  override fun observeBudget(id: String): Flow<Budget?> = flow {
    ensurePlaces()
    combine(dao.observeBudgets(), dao.observePlaces()) { budgets, places ->
      assemble(budgets, places).firstOrNull { it.id == id }
    }.collect { emit(it) }
  }

  override fun observePlaces(): Flow<List<Place>> = flow {
    ensurePlaces()
    dao.observePlaces().collect { places -> emit(places.map { it.toDomain() }) }
  }

  override suspend fun createBudget(
    title: String,
    period: Period,
    expenseGroup: String,
    savingsGroup: String,
    copyPrevious: Boolean,
  ): String {
    ensurePlaces()
    val id = UUID.randomUUID().toString()
    database.withTransaction {
      val places = dao.loadPlaces()
      val previous = dao.loadBudgets()
        .map { it.toDomain(places) }
        .maxWithOrNull(compareBy<Budget> { it.period.start }.thenBy { it.createdAt })
      dao.insertBudget(
        BudgetEntity(
        id = id,
        title = title.trim(),
        periodKind = period.kind.name,
        startEpochDay = period.start.toEpochDay(),
        endEpochDay = period.end.toEpochDay(),
        expectedSalary = 0,
        actualSalary = null,
        releasedEpochDay = null,
        createdAt = System.currentTimeMillis(),
        sortOrder = dao.minBudgetSort() - 1,
        ),
      )
      val template = if (copyPrevious) previous?.toTemplate() else null
      if (template == null) {
        dao.insertGroups(
          listOf(
            GroupEntity(UUID.randomUUID().toString(), id, expenseGroup, newLineIsSetAside = false, sortOrder = 0),
            GroupEntity(UUID.randomUUID().toString(), id, savingsGroup, newLineIsSetAside = true, sortOrder = 1),
          ),
        )
      } else {
        template.forEachIndexed { index, group ->
          val groupId = UUID.randomUUID().toString()
          dao.insertGroup(
            GroupEntity(groupId, id, group.name, group.newLineIsSetAside, index),
          )
          group.lines.forEachIndexed { lineIndex, line ->
            dao.insertLine(
              LineEntity(
                id = UUID.randomUUID().toString(),
                groupId = groupId,
                budgetId = id,
                name = line.name,
                expected = line.amount,
                actual = null,
                direction = line.direction.name,
                fundedBy = line.fundedBy.name,
                placeId = line.placeId,
                sortOrder = lineIndex,
              ),
            )
          }
        }
      }
    }
    return id
  }

  override suspend fun updateTitle(id: String, title: String) {
    dao.updateTitle(id, title.trim())
  }

  override suspend fun updateSalary(id: String, amount: Long?) {
    dao.updateActualSalary(id, amount)
  }

  override suspend fun updateReleased(id: String, day: LocalDate?) {
    dao.updateReleased(id, day?.toEpochDay())
  }

  override suspend fun updatePeriod(id: String, period: Period) {
    dao.updatePeriod(id, period.kind.name, period.start.toEpochDay(), period.end.toEpochDay())
  }

  override suspend fun moveBudget(id: String, up: Boolean) {
    val ordered = dao.loadBudgets()
      .map { it.budget.id to it.budget.sortOrder }
      .sortedBy { it.second }
    swap(ordered, id, up, dao::updateBudgetSort)
  }

  override suspend fun deleteBudget(id: String) {
    dao.deleteBudget(id)
  }

  override suspend fun addGroup(budgetId: String, name: String) {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return
    val sort = dao.maxGroupSort(budgetId) + 1
    dao.insertGroup(GroupEntity(UUID.randomUUID().toString(), budgetId, trimmed, newLineIsSetAside = false, sortOrder = sort))
  }

  override suspend fun renameGroup(id: String, name: String) {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return
    dao.renameGroup(id, trimmed)
  }

  override suspend fun deleteGroup(id: String) {
    dao.deleteGroup(id)
  }

  override suspend fun addLine(budgetId: String, groupId: String, line: LineWrite) {
    val group = dao.findGroup(groupId) ?: return
    if (group.budgetId != budgetId) return
    val sort = dao.maxLineSort(groupId) + 1
    dao.insertLine(
      LineEntity(
        id = UUID.randomUUID().toString(),
        groupId = groupId,
        budgetId = budgetId,
        name = line.name.trim(),
        expected = line.amount,
        actual = null,
        direction = line.direction.name,
        fundedBy = normalizedFund(line.direction, line.fundedBy).name,
        placeId = line.placeId,
        sortOrder = sort,
      ),
    )
  }

  override suspend fun updateLine(id: String, line: LineWrite) {
    dao.updateLine(
      id = id,
      name = line.name.trim(),
      expected = line.amount,
      actual = null,
      direction = line.direction.name,
      fundedBy = normalizedFund(line.direction, line.fundedBy).name,
      placeId = line.placeId,
    )
  }

  override suspend fun deleteLine(id: String) {
    dao.deleteLine(id)
  }

  override suspend fun addPlace(name: String): String? {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return null
    ensurePlaces()
    val id = UUID.randomUUID().toString()
    dao.insertPlace(PlaceEntity(id, trimmed, dao.maxPlaceSort() + 1))
    return id
  }

  override suspend fun renamePlace(id: String, name: String): Boolean {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return false
    dao.renamePlace(id, trimmed)
    return true
  }

  override suspend fun deletePlace(id: String): Boolean {
    if (dao.lineCountForPlace(id) > 0) return false
    dao.deletePlace(id)
    return true
  }

  override suspend fun movePlace(id: String, up: Boolean) {
    swap(dao.loadPlaces().map { it.id to it.sortOrder }, id, up, dao::updatePlaceSort)
  }

  private suspend fun swap(
    ordered: List<Pair<String, Int>>,
    id: String,
    up: Boolean,
    write: suspend (String, Int) -> Unit,
  ) {
    val index = ordered.indexOfFirst { it.first == id }
    val target = index + if (up) -1 else 1
    if (index < 0 || target !in ordered.indices) return
    val current = ordered[index]
    val other = ordered[target]
    database.withTransaction {
      write(current.first, other.second)
      write(other.first, current.second)
    }
  }

  private suspend fun ensurePlaces() {
    seedMutex.withLock {
      if (dao.placeCount() > 0) return
      dao.insertPlaces(
        listOf(
          PlaceEntity(PlaceIds.GCASH, "GCash", 0),
          PlaceEntity(PlaceIds.BDO, "BDO", 1),
          PlaceEntity(PlaceIds.CASH, "Cash", 2),
        ),
      )
    }
  }

  private fun assemble(
    budgets: List<BudgetAggregate>,
    places: List<PlaceEntity>,
  ): List<Budget> = budgets.sortedBy { it.budget.sortOrder }.map { it.toDomain(places) }.withBroughtForward()
}
