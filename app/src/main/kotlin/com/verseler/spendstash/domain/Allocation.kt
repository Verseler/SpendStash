package com.verseler.spendstash.domain

data class Figure(
  val amount: Long?,
  val percent: Double?,
  val alert: Boolean,
)

data class GroupAllocation(
  val groupId: String,
  val amount: Long,
  val percent: Double?,
  val alert: Boolean,
)

data class Allocation(
  val leftOver: Figure,
  val savings: Long,
  val groups: List<GroupAllocation>,
)

// Period net only. Brought-forward savings are added outside this, or a later period would count them twice.
fun allocate(budget: Budget): Allocation {
  var salaryUsed = 0L
  var savings = 0L
  val groups = budget.groups.map { group ->
    var amount = 0L
    var salaryPart = 0L
    for (line in group.lines) {
      amount += line.amount
      if (line.fundedBy == FundedBy.SALARY) salaryPart += line.amount
      if (line.direction == Direction.SET_ASIDE) savings += line.amount
      else if (line.fundedBy == FundedBy.SAVINGS) savings -= line.amount
    }
    salaryUsed += salaryPart
    GroupAllocation(
      groupId = group.id,
      amount = amount,
      percent = percent(salaryPart, budget.salary),
      alert = budget.salary != null && budget.salary > 0 && salaryPart > budget.salary,
    )
  }
  return Allocation(
    leftOver = leftOver(budget.salary?.takeUnless { it == 0L }, salaryUsed),
    savings = savings,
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
