package com.verseler.spendstash.domain

import java.util.Locale

fun parseMoney(text: String): Long? {
  val cleaned = text.trim().replace("₱", "").replace(",", "").replace(" ", "")
  if (cleaned.isEmpty() || cleaned.startsWith("-")) return null
  val parts = cleaned.split('.')
  if (parts.size > 2) return null
  val pesosText = parts[0].ifEmpty { "0" }
  if (pesosText.length > 12 || pesosText.any { !it.isDigit() }) return null
  val centsText = if (parts.size == 2) parts[1] else "0"
  if (centsText.length > 2 || centsText.any { !it.isDigit() }) return null
  val pesos = pesosText.toLongOrNull() ?: return null
  val cents = centsText.padEnd(2, '0').toLongOrNull() ?: return null
  return pesos * 100 + cents
}

fun formatPeso(centavos: Long): String {
  val negative = centavos < 0
  val abs = if (centavos == Long.MIN_VALUE) return "-₱92,233,720,368,547,758.08" else kotlin.math.abs(centavos)
  val pesos = abs / 100
  val cents = (abs % 100).toInt()
  val grouped = String.format(Locale.US, "%,d", pesos)
  val sign = if (negative) "-" else ""
  return "$sign₱$grouped.${cents.toString().padStart(2, '0')}"
}

fun formatEditable(centavos: Long): String {
  val pesos = centavos / 100
  val cents = (centavos % 100).toInt()
  return if (cents == 0) pesos.toString() else "$pesos.${cents.toString().padStart(2, '0')}"
}

fun formatPercent(value: Double): String = String.format(Locale.US, "%.1f%%", value)
