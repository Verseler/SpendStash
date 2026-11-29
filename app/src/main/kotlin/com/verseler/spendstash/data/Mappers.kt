package com.verseler.spendstash.data

import com.verseler.spendstash.data.local.BudgetAggregate
import com.verseler.spendstash.data.local.GroupAggregate
import com.verseler.spendstash.data.local.LineEntity
import com.verseler.spendstash.data.local.PlaceEntity
import com.verseler.spendstash.domain.Budget
import com.verseler.spendstash.domain.BudgetGroup
import com.verseler.spendstash.domain.BudgetLine
import com.verseler.spendstash.domain.Direction
import com.verseler.spendstash.domain.FundedBy
import com.verseler.spendstash.domain.Period
import com.verseler.spendstash.domain.PeriodKind
import com.verseler.spendstash.domain.Place
import java.time.LocalDate

fun PlaceEntity.toDomain() = Place(id = id, name = name)

fun BudgetAggregate.toDomain(places: List<PlaceEntity>): Budget {
  val names = places.associate { it.id to it.name }
  return Budget(
    id = budget.id,
    title = budget.title,
    period = Period(
      kind = PeriodKind.valueOf(budget.periodKind),
      start = LocalDate.ofEpochDay(budget.startEpochDay),
      end = LocalDate.ofEpochDay(budget.endEpochDay),
    ),
    expectedSalary = budget.expectedSalary,
    actualSalary = budget.actualSalary,
    releasedOn = budget.releasedEpochDay?.let(LocalDate::ofEpochDay),
    createdAt = budget.createdAt,
    groups = groups.sortedBy { it.group.sortOrder }.map { it.toDomain(names) },
  )
}

private fun GroupAggregate.toDomain(placeNames: Map<String, String>) = BudgetGroup(
  id = group.id,
  name = group.name,
  newLineIsSetAside = group.newLineIsSetAside,
  lines = lines.sortedBy { it.sortOrder }.map { it.toDomain(placeNames) },
)

private fun LineEntity.toDomain(placeNames: Map<String, String>) = BudgetLine(
  id = id,
  name = name,
  expected = expected,
  actual = actual,
  direction = Direction.valueOf(direction),
  fundedBy = FundedBy.valueOf(fundedBy),
  placeId = placeId,
  placeName = placeNames[placeId].orEmpty(),
)
