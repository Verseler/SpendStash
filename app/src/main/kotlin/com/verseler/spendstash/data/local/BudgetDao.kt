package com.verseler.spendstash.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class GroupAggregate(
  @Embedded val group: GroupEntity,
  @Relation(parentColumn = "id", entityColumn = "groupId")
  val lines: List<LineEntity>,
)

data class BudgetAggregate(
  @Embedded val budget: BudgetEntity,
  @Relation(entity = GroupEntity::class, parentColumn = "id", entityColumn = "budgetId")
  val groups: List<GroupAggregate>,
)

@Dao
interface BudgetDao {
  @Transaction
  @Query("SELECT * FROM budgets")
  fun observeBudgets(): Flow<List<BudgetAggregate>>

  @Transaction
  @Query("SELECT * FROM budgets WHERE id = :id")
  fun observeBudget(id: String): Flow<BudgetAggregate?>

  @Transaction
  @Query("SELECT * FROM budgets")
  suspend fun loadBudgets(): List<BudgetAggregate>

  @Query("SELECT * FROM places ORDER BY sortOrder ASC")
  fun observePlaces(): Flow<List<PlaceEntity>>

  @Query("SELECT * FROM places ORDER BY sortOrder ASC")
  suspend fun loadPlaces(): List<PlaceEntity>

  @Query("SELECT COUNT(*) FROM places")
  suspend fun placeCount(): Int

  @Insert
  suspend fun insertPlaces(places: List<PlaceEntity>)

  @Insert
  suspend fun insertPlace(place: PlaceEntity)

  @Query("UPDATE places SET name = :name, color = :color WHERE id = :id")
  suspend fun renamePlace(id: String, name: String, color: Int)

  @Query("DELETE FROM places WHERE id = :id")
  suspend fun deletePlace(id: String)

  @Query("SELECT COUNT(*) FROM budget_lines WHERE placeId = :placeId")
  suspend fun lineCountForPlace(placeId: String): Int

  @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM places")
  suspend fun maxPlaceSort(): Int

  @Query("UPDATE places SET sortOrder = :sortOrder WHERE id = :id")
  suspend fun updatePlaceSort(id: String, sortOrder: Int)

  @Query("SELECT COALESCE(MIN(sortOrder), 1) FROM budgets")
  suspend fun minBudgetSort(): Int

  @Query("UPDATE budgets SET sortOrder = :sortOrder WHERE id = :id")
  suspend fun updateBudgetSort(id: String, sortOrder: Int)

  @Insert
  suspend fun insertBudget(budget: BudgetEntity)

  @Insert
  suspend fun insertGroups(groups: List<GroupEntity>)

  @Query("UPDATE budgets SET title = :title WHERE id = :id")
  suspend fun updateTitle(id: String, title: String)

  @Query("UPDATE budgets SET expectedSalary = :amount WHERE id = :id")
  suspend fun updateExpectedSalary(id: String, amount: Long)

  @Query("UPDATE budgets SET actualSalary = :amount WHERE id = :id")
  suspend fun updateActualSalary(id: String, amount: Long?)

  @Query("UPDATE budgets SET releasedEpochDay = :day WHERE id = :id")
  suspend fun updateReleased(id: String, day: Long?)

  @Query(
    """
    UPDATE budgets
    SET periodKind = :kind, startEpochDay = :start, endEpochDay = :end
    WHERE id = :id
    """
  )
  suspend fun updatePeriod(id: String, kind: String, start: Long, end: Long)

  @Query("DELETE FROM budgets WHERE id = :id")
  suspend fun deleteBudget(id: String)

  @Query("SELECT * FROM budget_groups WHERE id = :id")
  suspend fun findGroup(id: String): GroupEntity?

  @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM budget_groups WHERE budgetId = :budgetId")
  suspend fun maxGroupSort(budgetId: String): Int

  @Insert
  suspend fun insertGroup(group: GroupEntity)

  @Query("UPDATE budget_groups SET name = :name WHERE id = :id")
  suspend fun renameGroup(id: String, name: String)

  @Query("DELETE FROM budget_groups WHERE id = :id")
  suspend fun deleteGroup(id: String)

  @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM budget_lines WHERE groupId = :groupId")
  suspend fun maxLineSort(groupId: String): Int

  @Insert
  suspend fun insertLine(line: LineEntity)

  @Query(
    """
    UPDATE budget_lines
    SET name = :name, expected = :expected, actual = :actual,
        direction = :direction, fundedBy = :fundedBy, placeId = :placeId
    WHERE id = :id
    """
  )
  suspend fun updateLine(
    id: String,
    name: String,
    expected: Long,
    actual: Long?,
    direction: String,
    fundedBy: String,
    placeId: String,
  )

  @Query("DELETE FROM budget_lines WHERE id = :id")
  suspend fun deleteLine(id: String)
}
