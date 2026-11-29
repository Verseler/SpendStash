package com.verseler.spendstash.presentation.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.verseler.spendstash.R
import com.verseler.spendstash.domain.formatPercent
import com.verseler.spendstash.domain.formatPeso
import com.verseler.spendstash.presentation.budget.MoneyFigure

@Composable
fun LedgerAmount(
  figure: MoneyFigure,
  modifier: Modifier = Modifier,
  showPercent: Boolean = true,
) {
  val color = when {
    figure.alert -> MaterialTheme.colorScheme.error
    figure.amount != null -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
  }
  val weight = if (figure.amount != null) FontWeight.SemiBold else FontWeight.Normal
  if (figure.amount == null && (figure.percent == null || !showPercent)) {
    Text(
      text = stringResource(R.string.dash),
      modifier = modifier,
      color = color,
      style = MaterialTheme.typography.titleMedium,
      softWrap = false,
    )
    return
  }
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = figure.amount?.let { formatPeso(it) } ?: stringResource(R.string.dash),
      color = color,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = weight,
      softWrap = false,
    )
    if (showPercent) {
      Text(
        text = figure.percent?.let { formatPercent(it) } ?: stringResource(R.string.dash),
        color = color,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = if (figure.percent != null) FontWeight.SemiBold else FontWeight.Normal,
        softWrap = false,
      )
    }
  }
}

@Composable
fun pesoOrDash(amount: Long?): String = amount?.let { formatPeso(it) } ?: stringResource(R.string.dash)

@Composable
fun percentOrDash(percent: Double?): String = percent?.let { formatPercent(it) } ?: stringResource(R.string.dash)
