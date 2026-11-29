package com.verseler.spendstash.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CarryTest {
  @Test
  fun remainderCarriesForwardWithoutDoubleCounting() {
    val january = budget("jan", 1, setAside = 100_000)
    val february = budget("feb", 2, setAside = 50_000)
    val march = budget("mar", 3, setAside = 0)
    val carried = listOf(march, january, february).withBroughtForward().associateBy { it.id }

    assertEquals(0L, carried.getValue("jan").broughtForward)
    assertEquals(100_000L, carried.getValue("feb").broughtForward)
    assertEquals(150_000L, carried.getValue("mar").broughtForward)
    assertEquals(150_000L, savingsNow(carried.getValue("mar").broughtForward, allocate(carried.getValue("mar")).savings))
  }

  @Test
  fun overlappingPeriodsDoNotCarryIntoEachOther() {
    val month = budget("month", 11, setAside = 10_000)
    val week = month.copy(
      id = "week",
      period = weekly(LocalDate.of(2026, 11, 29)),
    )
    val carried = listOf(month, week).withBroughtForward()

    assertEquals(0L, carried.first { it.id == "month" }.broughtForward)
    assertEquals(0L, carried.first { it.id == "week" }.broughtForward)
  }

  @Test
  fun templateKeepsAmounts() {
    val source = budget("nov", 11, setAside = 200_000)
    val line = source.toTemplate().single().lines.single()

    assertEquals(true, source.toTemplate().single().newLineIsSetAside)
    assertEquals("Phone", line.name)
    assertEquals(200_000L, line.amount)
    assertEquals(Direction.SET_ASIDE, line.direction)
    assertEquals(FundedBy.SALARY, line.fundedBy)
    assertEquals(PlaceIds.GCASH, line.placeId)
  }

  private fun budget(id: String, month: Int, setAside: Long) = Budget(
    id = id,
    title = id,
    period = monthly(YearMonth.of(2026, month)),
    salary = 200_000,
    releasedOn = null,
    createdAt = month.toLong(),
    groups = listOf(
      BudgetGroup(
        id = "$id-savings",
        name = "Savings",
        newLineIsSetAside = true,
        lines = listOf(
          BudgetLine(
            id = "$id-phone",
            name = "Phone",
            amount = setAside,
            direction = Direction.SET_ASIDE,
            fundedBy = FundedBy.SALARY,
            placeId = PlaceIds.GCASH,
            placeName = "GCash",
          ),
        ),
      ),
    ),
  )
}
