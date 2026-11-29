package com.verseler.spendstash.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val monthYear: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)
private val shortMonthYear: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.US)
private val dayMonthYear: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)
private val dayMonth: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.US)

fun monthly(month: YearMonth): Period =
  Period(PeriodKind.MONTHLY, month.atDay(1), month.atEndOfMonth())

fun semiMonthly(month: YearMonth, half: MonthHalf): Period = when (half) {
  MonthHalf.FIRST -> Period(PeriodKind.SEMI_MONTHLY, month.atDay(1), month.atDay(15))
  MonthHalf.SECOND -> Period(PeriodKind.SEMI_MONTHLY, month.atDay(16), month.atEndOfMonth())
}

fun weekly(day: LocalDate): Period {
  val start = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
  return Period(PeriodKind.WEEKLY, start, start.plusDays(6))
}

fun daily(day: LocalDate): Period = Period(PeriodKind.DAILY, day, day)

fun range(start: LocalDate, end: LocalDate): Period? =
  if (end.isBefore(start)) null else Period(PeriodKind.RANGE, start, end)

fun formatDay(date: LocalDate): String = dayMonthYear.format(date)

fun Period.label(): String = when (kind) {
  PeriodKind.MONTHLY -> monthYear.format(start)
  PeriodKind.DAILY -> dayMonthYear.format(start)
  PeriodKind.SEMI_MONTHLY -> "${start.dayOfMonth}–${end.dayOfMonth} ${shortMonthYear.format(start)}"
  PeriodKind.WEEKLY, PeriodKind.RANGE -> span(start, end)
}

fun describeDraft(
  kind: PeriodKind,
  anchor: LocalDate,
  half: MonthHalf,
  rangeEnd: LocalDate,
): String? {
  val period = when (kind) {
    PeriodKind.MONTHLY -> monthly(YearMonth.from(anchor))
    PeriodKind.SEMI_MONTHLY -> semiMonthly(YearMonth.from(anchor), half)
    PeriodKind.WEEKLY -> weekly(anchor)
    PeriodKind.DAILY -> daily(anchor)
    PeriodKind.RANGE -> range(anchor, rangeEnd)
  }
  return period?.label()
}

private fun span(start: LocalDate, end: LocalDate): String = when {
  start == end -> dayMonthYear.format(start)
  start.year == end.year && start.month == end.month ->
    "${start.dayOfMonth}–${end.dayOfMonth} ${shortMonthYear.format(start)}"
  start.year == end.year -> "${dayMonth.format(start)} – ${dayMonthYear.format(end)}"
  else -> "${dayMonthYear.format(start)} – ${dayMonthYear.format(end)}"
}
