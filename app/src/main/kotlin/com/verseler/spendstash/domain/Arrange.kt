package com.verseler.spendstash.domain

import kotlin.math.roundToInt

const val POCKET_COLOR_COUNT = 8

fun nextPocketColor(used: List<Int>): Int {
  val taken = used.map { it.mod(POCKET_COLOR_COUNT) }.toSet()
  return (0 until POCKET_COLOR_COUNT).firstOrNull { it !in taken } ?: 0
}

fun reorderTarget(from: Int, offsetPx: Float, spanPx: Float, count: Int): Int {
  if (count <= 0) return 0
  if (count == 1 || spanPx <= 0f) return from.coerceIn(0, count - 1)
  return (from + (offsetPx / spanPx).roundToInt()).coerceIn(0, count - 1)
}

fun movedIds(ids: List<String>, from: Int, target: Int): List<String> {
  if (from == target || from !in ids.indices || target !in ids.indices) return ids
  val next = ids.toMutableList()
  next.add(target, next.removeAt(from))
  return next
}

fun dragShiftPx(index: Int, from: Int, target: Int, spanPx: Float, offsetPx: Float): Float = when {
  index == from -> offsetPx
  target > from && index in (from + 1)..target -> -spanPx
  target < from && index in target until from -> spanPx
  else -> 0f
}
