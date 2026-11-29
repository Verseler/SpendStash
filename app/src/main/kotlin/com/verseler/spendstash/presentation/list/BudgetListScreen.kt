package com.verseler.spendstash.presentation.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.verseler.spendstash.R
import com.verseler.spendstash.domain.Budget
import com.verseler.spendstash.domain.BudgetRepository
import com.verseler.spendstash.domain.allocate
import com.verseler.spendstash.domain.label
import com.verseler.spendstash.presentation.budget.MoneyFigure
import com.verseler.spendstash.presentation.common.pesoOrDash
import com.verseler.spendstash.presentation.spendStashRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

@Immutable
data class BudgetListItem(
  val id: String,
  val title: String,
  val periodLabel: String,
  val leftOver: MoneyFigure,
)

sealed interface BudgetListState {
  data object Loading : BudgetListState
  data class Ready(val items: List<BudgetListItem>) : BudgetListState
}

class BudgetListViewModel(repository: BudgetRepository) : ViewModel() {
  val state: StateFlow<BudgetListState> = repository.observeBudgets()
    .map { budgets -> BudgetListState.Ready(budgets.map { it.toItem() }) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetListState.Loading)
}

private fun Budget.toItem(): BudgetListItem {
  val left = allocate(this).actualLeftOver
  return BudgetListItem(id, title, period.label(), MoneyFigure(left.amount, left.percent, left.alert))
}

@Composable
fun BudgetListRoute(onCreate: () -> Unit, onOpen: (String) -> Unit) {
  val repository = spendStashRepository()
  val viewModel = viewModel { BudgetListViewModel(repository) }
  val state by viewModel.state.collectAsStateWithLifecycle()
  BudgetListScreen(state = state, onCreate = onCreate, onOpen = onOpen)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetListScreen(
  state: BudgetListState,
  onCreate: () -> Unit,
  onOpen: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier,
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        title = { Text(stringResource(R.string.app_name)) },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    bottomBar = {
      Button(onClick = onCreate, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Text(stringResource(R.string.new_budget))
      }
    },
  ) { padding ->
    when (state) {
      BudgetListState.Loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
      is BudgetListState.Ready -> BudgetList(state.items, onOpen, Modifier.padding(padding))
    }
  }
}

@Composable
private fun BudgetList(items: List<BudgetListItem>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
  LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
    if (items.isEmpty()) {
      item(key = "empty", contentType = "empty") {
        Text(
          text = stringResource(R.string.empty_budgets),
          modifier = Modifier.padding(24.dp),
          style = MaterialTheme.typography.bodyLarge,
        )
      }
    }
    items(items = items, key = { it.id }, contentType = { "budget" }) { item ->
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 72.dp)
          .clickable(role = Role.Button, onClick = { onOpen(item.id) })
          .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Text(item.periodLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(horizontalAlignment = Alignment.End) {
          val amount = pesoOrDash(item.leftOver.amount)
          Text(
            text = amount,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (item.leftOver.amount != null) FontWeight.SemiBold else FontWeight.Normal,
            color = when {
              item.leftOver.alert -> MaterialTheme.colorScheme.error
              item.leftOver.amount != null -> MaterialTheme.colorScheme.primary
              else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            softWrap = false,
          )
          Text(stringResource(R.string.left_over), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
  }
}
