package com.verseler.spendstash.domain

data class PocketTotal(
  val id: String,
  val name: String,
  val amount: Long,
)

fun pocketTotals(budgets: List<Budget>, places: List<Place>): List<PocketTotal> {
  val sums = HashMap<String, Long>()
  for (budget in budgets) {
    for (group in budget.groups) {
      for (line in group.lines) {
        sums[line.placeId] = (sums[line.placeId] ?: 0L) + line.amount
      }
    }
  }
  return places.map { place -> PocketTotal(place.id, place.name, sums[place.id] ?: 0L) }
}
