package com.verseler.spendstash.presentation.common

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.verseler.spendstash.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateDialog(
  initial: LocalDate,
  onConfirm: (LocalDate) -> Unit,
  onDismiss: () -> Unit,
  onClear: (() -> Unit)? = null,
) {
  val state = rememberDatePickerState(initialSelectedDateMillis = initial.toPickerMillis())
  DatePickerDialog(
    onDismissRequest = onDismiss,
    confirmButton = {
      TextButton(
        onClick = {
          val picked = state.selectedDateMillis?.toLocalDateFromPicker()
          if (picked != null) onConfirm(picked) else onDismiss()
        },
      ) { Text(stringResource(R.string.save)) }
    },
    dismissButton = {
      if (onClear != null) {
        TextButton(onClick = onClear) { Text(stringResource(R.string.clear)) }
      } else {
        TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
      }
    },
  ) { DatePicker(state = state) }
}

private fun LocalDate.toPickerMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toLocalDateFromPicker(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
