package com.verseler.spendstash.domain

import java.time.LocalDate

data class PocketTotal(
  val id: String,
  val name: String,
  val amount: Long,
  val color: Int,
)

// Home pockets are released savings. Spend stays out, and a budget counts once today is on or after its release date.
fun pocketTotals(budgets: List<Budget>, places: List<Place>, today: LocalDate): List<PocketTotal> {
  val sums = HashMap<String, Long>()
  for (budget in budgets) {
    val released = budget.releasedOn ?: continue
    if (today.isBefore(released)) continue
    for (group in budget.groups) {
      for (line in group.lines) {
        if (line.direction != Direction.SET_ASIDE) continue
        sums[line.placeId] = (sums[line.placeId] ?: 0L) + line.amount
      }
    }
  }
  return places.map { place -> PocketTotal(place.id, place.name, sums[place.id] ?: 0L, place.color) }
}
