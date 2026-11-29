package com.verseler.spendstash.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "budgets")
data class BudgetEntity(
  @PrimaryKey val id: String,
  val title: String,
  val periodKind: String,
  val startEpochDay: Long,
  val endEpochDay: Long,
  val expectedSalary: Long,
  val actualSalary: Long?, // the salary; expectedSalary is unused after v2
  val releasedEpochDay: Long?,
  val createdAt: Long,
  val sortOrder: Int,
)

@Entity(
  tableName = "budget_groups",
  foreignKeys = [
    ForeignKey(
      entity = BudgetEntity::class,
      parentColumns = ["id"],
      childColumns = ["budgetId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index("budgetId")],
)
data class GroupEntity(
  @PrimaryKey val id: String,
  val budgetId: String,
  val name: String,
  val newLineIsSetAside: Boolean,
  val sortOrder: Int,
)

@Entity(tableName = "places")
data class PlaceEntity(
  @PrimaryKey val id: String,
  val name: String,
  val sortOrder: Int,
  val color: Int,
)

@Entity(
  tableName = "budget_lines",
  foreignKeys = [
    ForeignKey(
      entity = GroupEntity::class,
      parentColumns = ["id"],
      childColumns = ["groupId"],
      onDelete = ForeignKey.CASCADE,
    ),
    ForeignKey(
      entity = BudgetEntity::class,
      parentColumns = ["id"],
      childColumns = ["budgetId"],
      onDelete = ForeignKey.CASCADE,
    ),
    ForeignKey(
      entity = PlaceEntity::class,
      parentColumns = ["id"],
      childColumns = ["placeId"],
      onDelete = ForeignKey.RESTRICT,
    ),
  ],
  indices = [Index("groupId"), Index("budgetId"), Index("placeId")],
)
data class LineEntity(
  @PrimaryKey val id: String,
  val groupId: String,
  val budgetId: String,
  val name: String,
  val expected: Long, // the line amount; actual is unused after v2
  val actual: Long?,
  val direction: String,
  val fundedBy: String,
  val placeId: String,
  val sortOrder: Int,
)
