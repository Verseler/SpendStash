package com.verseler.spendstash

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object BudgetList : NavKey

@Serializable data object CreateBudget : NavKey

@Serializable data class BudgetRoute(val budgetId: String) : NavKey

@Serializable data class SummaryRoute(val budgetId: String) : NavKey
