package com.verseler.spendstash.domain

fun List<Budget>.withBroughtForward(): List<Budget> = map { budget ->
  val brought = filter { other ->
    other.id != budget.id && other.period.end.isBefore(budget.period.start)
  }.sumOf { allocate(it).actualSavings }
  budget.copy(broughtForward = brought)
}

fun savingsNow(broughtForward: Long, periodNet: Long): Long = broughtForward + periodNet
