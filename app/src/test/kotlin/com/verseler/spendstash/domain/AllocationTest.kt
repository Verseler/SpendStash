package com.verseler.spendstash.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class AllocationTest {
  @Test
  fun salaryFundedLinesLeaveTheRestAndSavingsFundedLinesStayOutOfThePercent() {
    val budget = budget(
      salary = 1_800_000,
      groups = listOf(
        group(
          "expenses",
          line("Rent", 800_000, Direction.SPEND, FundedBy.SALARY),
          line("Groceries", 40_000, Direction.SPEND, FundedBy.SAVINGS),
        ),
        group(
          "savings",
          line("New phone", 150_000, Direction.SET_ASIDE, FundedBy.SALARY),
          setAsideByDefault = true,
        ),
      ),
    )

    val result = allocate(budget)
    val expenses = result.groups[0]
    val savings = result.groups[1]

    assertEquals(850_000L, result.leftOver.amount)
    assertEquals(47.222, result.leftOver.percent!!, 0.001)
    assertEquals(110_000L, result.savings)

    assertEquals(840_000L, expenses.amount)
    assertEquals(44.444, expenses.percent!!, 0.001)

    assertEquals(150_000L, savings.amount)
    assertEquals(8.333, savings.percent!!, 0.001)

    val percentSum = expenses.percent + savings.percent + result.leftOver.percent
    assertEquals(100.0, percentSum, 0.001)
  }

  @Test
  fun aMissingOrZeroSalaryIsADash() {
    val budget = budget(
      salary = 1_800_000,
      groups = listOf(group("expenses", line("Rent", 0, Direction.SPEND, FundedBy.SALARY))),
    )
    val result = allocate(budget)
    assertEquals(1_800_000L, result.leftOver.amount)
    assertEquals(0.0, result.groups[0].percent!!, 0.001)

    val missing = allocate(budget.copy(salary = null))
    assertNull(missing.leftOver.amount)
    assertNull(missing.leftOver.percent)
    assertNull(missing.groups[0].percent)

    val zero = allocate(budget.copy(salary = 0))
    assertNull(zero.leftOver.amount)
    assertNull(zero.groups[0].percent)
  }

  @Test
  fun overBudgetAndOverdrawnSavingsStayVisible() {
    val over = allocate(
      budget(
        salary = 10_000,
        groups = listOf(group("expenses", line("Rent", 15_000, Direction.SPEND, FundedBy.SALARY))),
      ),
    )
    assertEquals(-5_000L, over.leftOver.amount)
    assertTrue(over.leftOver.alert)
    assertTrue(over.groups[0].alert)

    val drawn = allocate(
      budget(
        salary = 10_000,
        groups = listOf(
          group(
            "savings",
            line("Phone", 100, Direction.SET_ASIDE, FundedBy.SALARY),
            line("Case", 400, Direction.SPEND, FundedBy.SAVINGS),
          ),
        ),
      ),
    )
    assertEquals(-300L, drawn.savings)
  }

  @Test
  fun homePocketsCountReleasedSavingsOnly() {
    val today = LocalDate.of(2026, 11, 29)
    val spend = line("Rent", 800_000, Direction.SPEND, FundedBy.SALARY)
    val drawn = spend.copy(id = "case", name = "Case", amount = 40_000, fundedBy = FundedBy.SAVINGS)
    val aside = line("Phone", 150_000, Direction.SET_ASIDE, FundedBy.SALARY)
    val cash = spend.copy(id = "snack", name = "Snack", amount = 50_000, placeId = PlaceIds.CASH, placeName = "Cash")
    val places = listOf(Place(PlaceIds.GCASH, "GCash"), Place(PlaceIds.CASH, "Cash"), Place(PlaceIds.BDO, "BDO"))
    val released = budget(
      salary = 1_000_000,
      groups = listOf(group("mix", spend, drawn, aside, cash)),
    ).copy(releasedOn = today)
    val waiting = released.copy(
      id = "later",
      releasedOn = today.plusDays(1),
      groups = listOf(group("savings", aside.copy(id = "later-phone", amount = 999_000))),
    )
    val unreleased = released.copy(id = "none", releasedOn = null)

    val totals = pocketTotals(listOf(released, waiting, unreleased), places, today)
    assertEquals(150_000L, totals.first { it.id == PlaceIds.GCASH }.amount)
    assertEquals(0L, totals.first { it.id == PlaceIds.CASH }.amount)
    assertEquals(0L, totals.first { it.id == PlaceIds.BDO }.amount)

    val early = pocketTotals(listOf(released), places, today.minusDays(1))
    assertEquals(0L, early.first { it.id == PlaceIds.GCASH }.amount)
  }

  @Test
  fun setAsideIsFundedBySalary() {
    assertEquals(FundedBy.SALARY, normalizedFund(Direction.SET_ASIDE, FundedBy.SAVINGS))
    assertEquals(FundedBy.SAVINGS, normalizedFund(Direction.SPEND, FundedBy.SAVINGS))
  }

  @Test
  fun moneyParsesPesosAndRejectsJunk() {
    assertEquals(150_000L, parseMoney("1500"))
    assertEquals(150_050L, parseMoney("1500.5"))
    assertEquals(150_050L, parseMoney("₱1,500.50"))
    assertEquals(0L, parseMoney("0"))
    assertEquals(50L, parseMoney(".5"))
    assertNull(parseMoney(""))
    assertNull(parseMoney("-1"))
    assertNull(parseMoney("10.555"))
    assertEquals("₱1,500.50", formatPeso(150_050))
    assertEquals("₱0.00", formatPeso(0))
    assertEquals("-₱300.00", formatPeso(-30_000))
    assertEquals("47.2%", formatPercent(47.222))
  }

  @Test
  fun periodsSnapToTheAgreedBounds() {
    val week = weekly(LocalDate.of(2026, 11, 29))
    assertEquals(LocalDate.of(2026, 11, 23), week.start)
    assertEquals(LocalDate.of(2026, 11, 29), week.end)
    assertEquals("23–29 Nov 2026", week.label())

    val february = semiMonthly(YearMonth.of(2026, 2), MonthHalf.SECOND)
    assertEquals(LocalDate.of(2026, 2, 16), february.start)
    assertEquals(LocalDate.of(2026, 2, 28), february.end)

    val november = monthly(YearMonth.of(2026, 11))
    assertEquals("November 2026", november.label())
    assertNull(range(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1)))
  }

  private fun budget(salary: Long?, groups: List<BudgetGroup>) = Budget(
    id = "budget",
    title = "Payday",
    period = monthly(YearMonth.of(2026, 11)),
    salary = salary,
    releasedOn = null,
    createdAt = 0,
    groups = groups,
  )

  private fun group(id: String, vararg lines: BudgetLine, setAsideByDefault: Boolean = false) = BudgetGroup(
    id = id,
    name = id,
    newLineIsSetAside = setAsideByDefault,
    lines = lines.toList(),
  )

  private fun line(name: String, amount: Long, direction: Direction, fundedBy: FundedBy) = BudgetLine(
    id = name,
    name = name,
    amount = amount,
    direction = direction,
    fundedBy = fundedBy,
    placeId = PlaceIds.GCASH,
    placeName = "GCash",
  )
}
