package com.verseler.spendstash.presentation.budget

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.verseler.spendstash.presentation.spendStashRepository

@Composable
fun BudgetRoute(budgetId: String, onBack: () -> Unit, onSummary: () -> Unit) {
  val repository = spendStashRepository()
  val viewModel = viewModel { BudgetViewModel(budgetId, repository) }
  val state by viewModel.state.collectAsStateWithLifecycle()
  val onEvent = remember(viewModel) { { event: BudgetEvent -> viewModel.onEvent(event) } }
  val missing = state is BudgetScreenState.Missing
  LaunchedEffect(missing) { if (missing) onBack() }
  val snackbar = remember { SnackbarHostState() }
  val context = LocalContext.current
  LaunchedEffect(viewModel) {
    viewModel.effects.collect { effect ->
      when (effect) {
        is BudgetEffect.Message -> snackbar.showSnackbar(context.getString(effect.message))
      }
    }
  }
  when (val current = state) {
    BudgetScreenState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    BudgetScreenState.Missing -> Unit
    is BudgetScreenState.Ready -> BudgetScreen(
      ui = current.ui,
      snackbarHostState = snackbar,
      onEvent = onEvent,
      onBack = onBack,
      onSummary = onSummary,
    )
  }
}
