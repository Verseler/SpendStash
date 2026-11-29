package com.verseler.spendstash.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val FieldShape = RoundedCornerShape(12.dp)
val CardShape = RoundedCornerShape(16.dp)
val ButtonShape = RoundedCornerShape(12.dp)

val AppShapes = Shapes(
  extraSmall = RoundedCornerShape(8.dp),
  small = FieldShape,
  medium = CardShape,
  large = CardShape,
  extraLarge = RoundedCornerShape(20.dp),
)
