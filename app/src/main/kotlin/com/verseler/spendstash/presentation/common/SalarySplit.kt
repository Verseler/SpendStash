package com.verseler.spendstash.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.verseler.spendstash.domain.Allocation

fun splitWeights(allocation: Allocation): List<Float> {
  val left = allocation.actualLeftOver.percent ?: return emptyList()
  val parts = allocation.groups.map { (it.actualPercent ?: 0.0).toFloat().coerceAtLeast(0f) }
  return parts + left.toFloat().coerceAtLeast(0f)
}

@Composable
fun SalarySplitBar(weights: List<Float>, over: Boolean, modifier: Modifier = Modifier) {
  val track = MaterialTheme.colorScheme.surfaceVariant
  if (weights.isEmpty() || weights.all { it <= 0f }) {
    Box(
      modifier
        .fillMaxWidth()
        .height(12.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(track),
    )
    return
  }
  val primary = MaterialTheme.colorScheme.primary
  val error = MaterialTheme.colorScheme.error
  Row(
    modifier
      .fillMaxWidth()
      .height(12.dp)
      .clip(RoundedCornerShape(8.dp)),
  ) {
    weights.forEachIndexed { index, weight ->
      if (weight > 0f) {
        val last = index == weights.lastIndex
        val color = when {
          last -> track
          over -> error
          else -> primary.copy(alpha = (1f - index * 0.22f).coerceAtLeast(0.38f))
        }
        Box(Modifier.weight(weight).fillMaxHeight().background(color))
      }
    }
  }
}

@Composable
fun splitColor(index: Int, count: Int, over: Boolean): Color {
  val primary = MaterialTheme.colorScheme.primary
  if (over) return MaterialTheme.colorScheme.error
  if (index == count - 1) return MaterialTheme.colorScheme.surfaceVariant
  return primary.copy(alpha = (1f - index * 0.22f).coerceAtLeast(0.38f))
}
