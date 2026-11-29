package com.verseler.spendstash.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.verseler.spendstash.SpendStashApplication
import com.verseler.spendstash.domain.BudgetRepository

@Composable
fun spendStashRepository(): BudgetRepository {
  val context = LocalContext.current
  return (context.applicationContext as SpendStashApplication).repository
}
