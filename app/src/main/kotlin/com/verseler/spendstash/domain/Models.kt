package com.verseler.spendstash.domain

import java.time.LocalDate

enum class PeriodKind {
  MONTHLY,
  SEMI_MONTHLY,
  WEEKLY,
  DAILY,
  RANGE,
}

enum class MonthHalf {
  FIRST,
  SECOND,
}

enum class Direction {
  SPEND,
  SET_ASIDE,
}

enum class FundedBy {
  SALARY,
  SAVINGS,
}

data class Period(
  val kind: PeriodKind,
  val start: LocalDate,
  val end: LocalDate,
) {
  init {
    require(!end.isBefore(start))
  }
}

data class Place(
  val id: String,
  val name: String,
)

object PlaceIds {
  const val GCASH = "place-gcash"
  const val BDO = "place-bdo"
  const val CASH = "place-cash"
}

data class BudgetLine(
  val id: String,
  val name: String,
  val expected: Long,
  val actual: Long?,
  val direction: Direction,
  val fundedBy: FundedBy,
  val placeId: String,
  val placeName: String,
)

data class BudgetGroup(
  val id: String,
  val name: String,
  val newLineIsSetAside: Boolean,
  val lines: List<BudgetLine>,
)

data class Budget(
  val id: String,
  val title: String,
  val period: Period,
  val expectedSalary: Long,
  val actualSalary: Long?,
  val releasedOn: LocalDate?,
  val createdAt: Long,
  val groups: List<BudgetGroup>,
  val broughtForward: Long = 0,
)

data class LineWrite(
  val name: String,
  val expected: Long,
  val actual: Long?,
  val direction: Direction,
  val fundedBy: FundedBy,
  val placeId: String,
)

fun normalizedFund(direction: Direction, fundedBy: FundedBy): FundedBy =
  if (direction == Direction.SET_ASIDE) FundedBy.SALARY else fundedBy

fun defaultPlaceId(places: List<Place>): String? =
  places.firstOrNull { it.id == PlaceIds.GCASH }?.id ?: places.firstOrNull()?.id
