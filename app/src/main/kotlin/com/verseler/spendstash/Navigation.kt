package com.verseler.spendstash

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.verseler.spendstash.presentation.budget.BudgetRoute as BudgetRouteScreen
import com.verseler.spendstash.presentation.create.CreateBudgetRoute
import com.verseler.spendstash.presentation.list.BudgetListRoute
import com.verseler.spendstash.presentation.summary.SummaryRoute as SummaryRouteScreen

@Composable
fun MainNavigation() {
  val backStack = rememberNavBackStack(BudgetList)
  NavDisplay(
    backStack = backStack,
    onBack = { backStack.removeLastOrNull() },
    entryDecorators = listOf(
      rememberSaveableStateHolderNavEntryDecorator(),
      rememberViewModelStoreNavEntryDecorator(),
    ),
    transitionSpec = { slideForward() },
    popTransitionSpec = { slideBack() },
    predictivePopTransitionSpec = { _ -> slideBack() },
    entryProvider = entryProvider {
      entry<BudgetList> {
        BudgetListRoute(
          onCreate = { backStack.add(CreateBudget) },
          onOpen = { id -> backStack.add(BudgetRoute(id)) },
        )
      }
      entry<CreateBudget> {
        CreateBudgetRoute(
          onBack = { backStack.removeLastOrNull() },
          onCreated = { id ->
            backStack.removeLastOrNull()
            backStack.add(BudgetRoute(id))
          },
        )
      }
      entry<BudgetRoute> { key ->
        BudgetRouteScreen(
          budgetId = key.budgetId,
          onBack = { backStack.removeLastOrNull() },
          onSummary = { backStack.add(SummaryRoute(key.budgetId)) },
        )
      }
      entry<SummaryRoute> { key ->
        SummaryRouteScreen(budgetId = key.budgetId, onBack = { backStack.removeLastOrNull() })
      }
    },
  )
}

private fun <T : Any> AnimatedContentTransitionScope<T>.slideForward(): ContentTransform =
  (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 6 }) togetherWith
    (fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { -it / 10 })

private fun <T : Any> AnimatedContentTransitionScope<T>.slideBack(): ContentTransform =
  (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { -it / 10 }) togetherWith
    (fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { it / 6 })
