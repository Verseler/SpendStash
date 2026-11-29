package com.verseler.spendstash.presentation.summary

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.verseler.spendstash.R
import com.verseler.spendstash.domain.Allocation
import com.verseler.spendstash.domain.Budget
import com.verseler.spendstash.domain.BudgetRepository
import com.verseler.spendstash.domain.GroupAllocation
import com.verseler.spendstash.domain.allocate
import com.verseler.spendstash.domain.formatPercent
import com.verseler.spendstash.domain.formatPeso
import com.verseler.spendstash.domain.label
import com.verseler.spendstash.domain.savingsNow
import com.verseler.spendstash.presentation.common.SalarySplitBar
import com.verseler.spendstash.presentation.common.splitColor
import com.verseler.spendstash.presentation.common.splitWeights
import com.verseler.spendstash.presentation.spendStashRepository
import com.verseler.spendstash.presentation.theme.CardShape
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface SummaryState {
  data object Loading : SummaryState
  data object Missing : SummaryState
  data class Ready(val budget: Budget, val allocation: Allocation) : SummaryState
}

class SummaryViewModel(budgetId: String, repository: BudgetRepository) : ViewModel() {
  val state: StateFlow<SummaryState> = repository.observeBudget(budgetId)
    .map { budget ->
      if (budget == null) SummaryState.Missing else SummaryState.Ready(budget, allocate(budget))
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SummaryState.Loading)
}

@Composable
fun SummaryRoute(budgetId: String, onBack: () -> Unit) {
  val repository = spendStashRepository()
  val viewModel = viewModel { SummaryViewModel(budgetId, repository) }
  val state by viewModel.state.collectAsStateWithLifecycle()
  val missing = state is SummaryState.Missing
  LaunchedEffect(missing) { if (missing) onBack() }
  SummaryScreen(state = state, onBack = onBack)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SummaryScreen(state: SummaryState, onBack: () -> Unit, modifier: Modifier = Modifier) {
  val title = (state as? SummaryState.Ready)?.budget?.title ?: stringResource(R.string.summary)
  Scaffold(
    modifier = modifier,
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
  ) { padding ->
    when (state) {
      SummaryState.Loading, SummaryState.Missing -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
        if (state is SummaryState.Loading) CircularProgressIndicator()
      }
      is SummaryState.Ready -> SummaryBody(state.budget, state.allocation, Modifier.padding(padding))
    }
  }
}

@Composable
private fun SummaryBody(budget: Budget, allocation: Allocation, modifier: Modifier = Modifier) {
  val groups = allocation.groups.associateBy { it.groupId }
  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(budget.period.label(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    FigureRow(
      label = stringResource(R.string.actual_salary),
      amount = budget.actualSalary?.let { formatPeso(it) } ?: stringResource(R.string.dash),
      percent = null,
      emphasized = budget.actualSalary != null,
      alert = false,
    )
    SalarySplit(budget, allocation)
    val now = savingsNow(budget.broughtForward, allocation.actualSavings)
    SummaryCard {
      FigureRow(
        label = stringResource(R.string.savings_now),
        amount = formatPeso(now),
        percent = null,
        emphasized = true,
        alert = now < 0,
      )
      if (budget.broughtForward != 0L) {
        QuietRow(stringResource(R.string.brought_forward), formatPeso(budget.broughtForward), null)
        QuietRow(
          stringResource(R.string.this_period),
          formatPeso(allocation.actualSavings),
          null,
        )
      }
      FigureRow(
        label = stringResource(R.string.left_over),
        amount = allocation.actualLeftOver.amount?.let { formatPeso(it) } ?: stringResource(R.string.dash),
        percent = allocation.actualLeftOver.percent?.let { formatPercent(it) },
        emphasized = allocation.actualLeftOver.amount != null,
        alert = allocation.actualLeftOver.alert,
      )
    }
    Text(stringResource(R.string.groups), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    budget.groups.forEach { group ->
      val math = groups.getValue(group.id)
      GroupActualRow(group.name, math)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
    Text(stringResource(R.string.expected), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    QuietRow(stringResource(R.string.expected_salary), formatPeso(budget.expectedSalary), null)
    QuietRow(
      stringResource(R.string.left_over),
      allocation.expectedLeftOver.amount?.let { formatPeso(it) } ?: stringResource(R.string.dash),
      allocation.expectedLeftOver.percent?.let { formatPercent(it) },
    )
    QuietRow(stringResource(R.string.savings), formatPeso(allocation.expectedSavings), null)
    budget.groups.forEach { group ->
      val math = groups.getValue(group.id)
      QuietRow(
        group.name,
        formatPeso(math.expectedAmount),
        math.expectedPercent?.let { formatPercent(it) },
      )
    }
  }
}

@Composable
private fun SalarySplit(budget: Budget, allocation: Allocation) {
  val weights = splitWeights(allocation)
  val over = allocation.actualLeftOver.alert
  SummaryCard {
    Text(stringResource(R.string.salary_split), style = MaterialTheme.typography.titleMedium)
    if (weights.isEmpty()) {
      Text(
        stringResource(R.string.actual_missing),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    } else {
      SalarySplitBar(weights = weights, over = over)
      budget.groups.forEachIndexed { index, group ->
        val math = allocation.groups.first { it.groupId == group.id }
        LegendRow(
          color = splitColor(index, weights.size, over),
          label = group.name,
          amount = formatPeso(math.actualAmount),
          percent = math.actualPercent?.let { formatPercent(it) },
        )
      }
      LegendRow(
        color = splitColor(weights.lastIndex, weights.size, over),
        label = stringResource(R.string.left_over),
        amount = allocation.actualLeftOver.amount?.let { formatPeso(it) } ?: stringResource(R.string.dash),
        percent = allocation.actualLeftOver.percent?.let { formatPercent(it) },
      )
    }
  }
}

@Composable
private fun SummaryCard(content: @Composable () -> Unit) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(CardShape)
      .background(MaterialTheme.colorScheme.surfaceContainerLow)
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CardShape)
      .padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    content = { content() },
  )
}

@Composable
private fun LegendRow(color: Color, label: String, amount: String, percent: String?) {
  Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(10.dp).clip(CircleShape).background(color))
    Spacer(Modifier.width(8.dp))
    Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(amount, style = MaterialTheme.typography.bodyMedium, softWrap = false)
    if (percent != null) {
      Text(percent, modifier = Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, softWrap = false)
    }
  }
}

@Composable
private fun GroupActualRow(name: String, math: GroupAllocation) {
  FigureRow(
    label = name,
    amount = formatPeso(math.actualAmount),
    percent = math.actualPercent?.let { formatPercent(it) },
    emphasized = true,
    alert = math.actualAlert,
  )
}

@Composable
private fun FigureRow(label: String, amount: String, percent: String?, emphasized: Boolean, alert: Boolean) {
  val color = when {
    alert -> MaterialTheme.colorScheme.error
    emphasized -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
  }
  Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    Text(
      text = amount,
      color = color,
      style = if (emphasized) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
      fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Normal,
      softWrap = false,
    )
    if (percent != null) {
      Text(
        text = percent,
        modifier = Modifier.padding(start = 8.dp),
        color = color,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        softWrap = false,
      )
    }
  }
}

@Composable
private fun QuietRow(label: String, amount: String, percent: String?) {
  Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(amount, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, softWrap = false)
    if (percent != null) {
      Text(
        text = percent,
        modifier = Modifier.padding(start = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        softWrap = false,
      )
    }
  }
}
