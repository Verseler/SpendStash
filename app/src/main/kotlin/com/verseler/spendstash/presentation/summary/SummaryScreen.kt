package com.verseler.spendstash.presentation.summary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.verseler.spendstash.presentation.spendStashRepository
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
    FigureRow(
      label = stringResource(R.string.left_over),
      amount = allocation.actualLeftOver.amount?.let { formatPeso(it) } ?: stringResource(R.string.dash),
      percent = allocation.actualLeftOver.percent?.let { formatPercent(it) },
      emphasized = allocation.actualLeftOver.amount != null,
      alert = allocation.actualLeftOver.alert,
    )
    FigureRow(
      label = stringResource(R.string.savings),
      amount = formatPeso(allocation.actualSavings),
      percent = null,
      emphasized = true,
      alert = allocation.actualSavings < 0,
    )
    Text(stringResource(R.string.groups), style = MaterialTheme.typography.titleMedium)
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
