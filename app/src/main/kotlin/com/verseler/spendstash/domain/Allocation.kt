package com.verseler.spendstash.domain

data class Figure(
  val amount: Long?,
  val percent: Double?,
  val alert: Boolean,
)

data class GroupAllocation(
  val groupId: String,
  val expectedAmount: Long,
  val actualAmount: Long,
  val expectedPercent: Double?,
  val actualPercent: Double?,
  val expectedAlert: Boolean,
  val actualAlert: Boolean,
)

data class Allocation(
  val expectedLeftOver: Figure,
  val actualLeftOver: Figure,
  val expectedSavings: Long,
  val actualSavings: Long,
  val groups: List<GroupAllocation>,
)

// Period net only. Brought-forward savings are added outside this, or a later period would count them twice.
fun allocate(budget: Budget): Allocation {
  var expectedSalaryUsed = 0L
  var actualSalaryUsed = 0L
  var expectedSavings = 0L
  var actualSavings = 0L
  val groups = budget.groups.map { group ->
    var expectedAmount = 0L
    var actualAmount = 0L
    var expectedSalaryPart = 0L
    var actualSalaryPart = 0L
    for (line in group.lines) {
      val actual = line.actual ?: 0L
      expectedAmount += line.expected
      actualAmount += actual
      if (line.fundedBy == FundedBy.SALARY) {
        expectedSalaryPart += line.expected
        actualSalaryPart += actual
      }
      when {
        line.direction == Direction.SET_ASIDE -> {
          expectedSavings += line.expected
          actualSavings += actual
        }
        line.fundedBy == FundedBy.SAVINGS -> {
          expectedSavings -= line.expected
          actualSavings -= actual
        }
      }
    }
    expectedSalaryUsed += expectedSalaryPart
    actualSalaryUsed += actualSalaryPart
    GroupAllocation(
      groupId = group.id,
      expectedAmount = expectedAmount,
      actualAmount = actualAmount,
      expectedPercent = percent(expectedSalaryPart, budget.expectedSalary),
      actualPercent = percent(actualSalaryPart, budget.actualSalary),
      expectedAlert = budget.expectedSalary > 0 && expectedSalaryPart > budget.expectedSalary,
      actualAlert = budget.actualSalary != null && budget.actualSalary > 0 && actualSalaryPart > budget.actualSalary,
    )
  }
  return Allocation(
    expectedLeftOver = leftOver(budget.expectedSalary.takeUnless { it == 0L }, expectedSalaryUsed),
    actualLeftOver = leftOver(budget.actualSalary?.takeUnless { it == 0L }, actualSalaryUsed),
    expectedSavings = expectedSavings,
    actualSavings = actualSavings,
    groups = groups,
  )
}

private fun percent(part: Long, whole: Long?): Double? {
  if (whole == null || whole == 0L) return null
  return part.toDouble() / whole.toDouble() * 100.0
}

private fun leftOver(salary: Long?, used: Long): Figure {
  if (salary == null) return Figure(amount = null, percent = null, alert = false)
  val left = salary - used
  return Figure(left, left.toDouble() / salary.toDouble() * 100.0, left < 0)
}
