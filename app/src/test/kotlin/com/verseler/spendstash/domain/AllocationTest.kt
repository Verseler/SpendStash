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
      expectedSalary = 2_000_000,
      actualSalary = 1_800_000,
      groups = listOf(
        group(
          "expenses",
          line("Rent", 800_000, 800_000, Direction.SPEND, FundedBy.SALARY),
          line("Groceries", 50_000, 40_000, Direction.SPEND, FundedBy.SAVINGS),
        ),
        group(
          "savings",
          line("New phone", 200_000, 150_000, Direction.SET_ASIDE, FundedBy.SALARY),
          setAsideByDefault = true,
        ),
      ),
    )

    val result = allocate(budget)
    val expenses = result.groups[0]
    val savings = result.groups[1]

    assertEquals(1_000_000L, result.expectedLeftOver.amount)
    assertEquals(50.0, result.expectedLeftOver.percent!!, 0.001)
    assertEquals(850_000L, result.actualLeftOver.amount)
    assertEquals(47.222, result.actualLeftOver.percent!!, 0.001)
    assertEquals(150_000L, result.expectedSavings)
    assertEquals(110_000L, result.actualSavings)

    assertEquals(850_000L, expenses.expectedAmount)
    assertEquals(40.0, expenses.expectedPercent!!, 0.001)
    assertEquals(840_000L, expenses.actualAmount)
    assertEquals(44.444, expenses.actualPercent!!, 0.001)

    assertEquals(200_000L, savings.expectedAmount)
    assertEquals(10.0, savings.expectedPercent!!, 0.001)
    assertEquals(150_000L, savings.actualAmount)
    assertEquals(8.333, savings.actualPercent!!, 0.001)

    val percentSum = expenses.actualPercent + savings.actualPercent + result.actualLeftOver.percent
    assertEquals(100.0, percentSum, 0.001)
  }

  @Test
  fun blankLineActualsCountAsZeroAndAMissingSalaryIsADash() {
    val budget = budget(
      expectedSalary = 2_000_000,
      actualSalary = 1_800_000,
      groups = listOf(group("expenses", line("Rent", 800_000, null, Direction.SPEND, FundedBy.SALARY))),
    )
    val result = allocate(budget)
    assertEquals(1_800_000L, result.actualLeftOver.amount)
    assertEquals(0.0, result.groups[0].actualPercent!!, 0.001)
    assertEquals(0L, result.groups[0].actualAmount)

    val noActual = allocate(budget.copy(actualSalary = null))
    assertNull(noActual.actualLeftOver.amount)
    assertNull(noActual.actualLeftOver.percent)
    assertNull(noActual.groups[0].actualPercent)

    val zeroActual = allocate(budget.copy(actualSalary = 0))
    assertNull(zeroActual.actualLeftOver.amount)
    val zeroExpected = allocate(budget.copy(expectedSalary = 0))
    assertNull(zeroExpected.expectedLeftOver.amount)
    assertNull(zeroExpected.groups[0].expectedPercent)
  }

  @Test
  fun overBudgetAndOverdrawnSavingsStayVisible() {
    val over = allocate(
      budget(
        expectedSalary = 10_000,
        actualSalary = 10_000,
        groups = listOf(group("expenses", line("Rent", 15_000, 15_000, Direction.SPEND, FundedBy.SALARY))),
      ),
    )
    assertEquals(-5_000L, over.actualLeftOver.amount)
    assertTrue(over.actualLeftOver.alert)
    assertTrue(over.groups[0].actualAlert)

    val drawn = allocate(
      budget(
        expectedSalary = 10_000,
        actualSalary = 10_000,
        groups = listOf(
          group(
            "savings",
            line("Phone", 100, 100, Direction.SET_ASIDE, FundedBy.SALARY),
            line("Case", 400, 400, Direction.SPEND, FundedBy.SAVINGS),
          ),
        ),
      ),
    )
    assertEquals(-300L, drawn.actualSavings)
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

  private fun budget(expectedSalary: Long, actualSalary: Long?, groups: List<BudgetGroup>) = Budget(
    id = "budget",
    title = "Payday",
    period = monthly(YearMonth.of(2026, 11)),
    expectedSalary = expectedSalary,
    actualSalary = actualSalary,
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

  private fun line(name: String, expected: Long, actual: Long?, direction: Direction, fundedBy: FundedBy) = BudgetLine(
    id = name,
    name = name,
    expected = expected,
    actual = actual,
    direction = direction,
    fundedBy = fundedBy,
    placeId = PlaceIds.GCASH,
    placeName = "GCash",
  )
}
