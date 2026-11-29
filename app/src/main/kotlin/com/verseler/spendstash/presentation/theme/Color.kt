package com.verseler.spendstash.presentation.theme

import androidx.compose.ui.graphics.Color

val Ink = Color(0xFF1A2420)
val InkQuiet = Color(0xFF56615C)
val Paper = Color(0xFFF3F5F4)
val PaperLow = Color(0xFFEEF2F0)
val PaperBand = Color(0xFFE7ECE9)
val Hairline = Color(0xFFD5DBD8)
val Actual = Color(0xFF0B5C45)
val ActualSoft = Color(0xFFD3EFE4)
val ActualOnSoft = Color(0xFF05281E)
val Over = Color(0xFF9C2F2F)

val InkDark = Color(0xFFE7EEEA)
val InkQuietDark = Color(0xFFC2CDC7)
val PaperDark = Color(0xFF101412)
val PaperLowDark = Color(0xFF191E1C)
val PaperBandDark = Color(0xFF1D2421)
val HairlineDark = Color(0xFF3A4540)
val ActualDark = Color(0xFF8FCBB4)
val ActualSoftDark = Color(0xFF0E4F3C)
val OverDark = Color(0xFFFFB4AB)

data class PocketDye(
  val ground: Color,
  val ink: Color,
  val mute: Color,
  val edge: Color,
)

// Pocket identity, not a second app accent. Deep grounds so the amount stays light in both themes.
val PocketDyes = listOf(
  PocketDye(Color(0xFF0F6A45), Color(0xFFF4FBF7), Color(0xFFD7EDE3), Color(0xFF084830)),
  PocketDye(Color(0xFF1E3A6E), Color(0xFFF4F7FD), Color(0xFFD5DEF0), Color(0xFF122448)),
  PocketDye(Color(0xFF8C3A28), Color(0xFFFFF7F3), Color(0xFFF3DDD4), Color(0xFF5C2418)),
  PocketDye(Color(0xFF5A3156), Color(0xFFFCF5F9), Color(0xFFE8D6E4), Color(0xFF3A1C38)),
  PocketDye(Color(0xFF8A5410), Color(0xFFFFF8EE), Color(0xFFF4E3C6), Color(0xFF5C3808)),
  PocketDye(Color(0xFF0E5C62), Color(0xFFF3FBFA), Color(0xFFD3EBEC), Color(0xFF083C40)),
  PocketDye(Color(0xFF7A2840), Color(0xFFFFF5F7), Color(0xFFF6D6DD), Color(0xFF4E1628)),
  PocketDye(Color(0xFF2C3834), Color(0xFFF4F7F5), Color(0xFFD6DFDB), Color(0xFF17211E)),
)

fun pocketDye(color: Int): PocketDye = PocketDyes[color.mod(PocketDyes.size)]
