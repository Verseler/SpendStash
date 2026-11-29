package com.verseler.spendstash.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ArrangeTest {
  @Test
  fun holdDragStepsByOneCardAndStopsAtTheEnds() {
    assertEquals(2, reorderTarget(from = 1, offsetPx = 90f, spanPx = 100f, count = 4))
    assertEquals(0, reorderTarget(from = 1, offsetPx = -140f, spanPx = 100f, count = 4))
    assertEquals(3, reorderTarget(from = 3, offsetPx = 400f, spanPx = 100f, count = 4))
    assertEquals(1, reorderTarget(from = 1, offsetPx = 40f, spanPx = 0f, count = 4))
  }

  @Test
  fun neighborsSlideOutOfTheHeldSlot() {
    assertEquals(80f, dragShiftPx(index = 1, from = 1, target = 2, spanPx = 100f, offsetPx = 80f))
    assertEquals(-100f, dragShiftPx(index = 2, from = 1, target = 2, spanPx = 100f, offsetPx = 80f))
    assertEquals(0f, dragShiftPx(index = 0, from = 1, target = 2, spanPx = 100f, offsetPx = 80f))
    assertEquals(listOf("a", "c", "b"), movedIds(listOf("a", "b", "c"), from = 1, target = 2))
  }

  @Test
  fun newPocketsTakeTheFirstFreeDye() {
    assertEquals(0, nextPocketColor(emptyList()))
    assertEquals(3, nextPocketColor(listOf(0, 1, 2)))
    assertEquals(1, nextPocketColor(listOf(0, 2)))
    assertEquals(0, nextPocketColor((0 until POCKET_COLOR_COUNT).toList()))
  }
}
