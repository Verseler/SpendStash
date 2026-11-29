package com.verseler.spendstash.presentation.budget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.verseler.spendstash.R
import com.verseler.spendstash.domain.Direction
import com.verseler.spendstash.domain.FundedBy
import com.verseler.spendstash.presentation.common.DateDialog
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetDialogs(ui: BudgetUi, onEvent: (BudgetEvent) -> Unit) {
  when (val editor = ui.editor) {
    Editor.None -> Unit
    is Editor.Line -> LineSheet(draft = editor.draft, places = ui.places, onEvent = onEvent)
    is Editor.Pockets -> PocketsSheet(editor = editor, places = ui.places, onEvent = onEvent)
    is Editor.RenameBudget -> NameDialog(
      title = stringResource(R.string.rename),
      value = editor.text,
      label = stringResource(R.string.budget_title),
      error = if (editor.error) stringResource(R.string.error_title) else null,
      onValue = { onEvent(BudgetEvent.TitleText(it)) },
      onSave = { onEvent(BudgetEvent.SaveTitle) },
      onDismiss = { onEvent(BudgetEvent.DismissEditor) },
    )
    is Editor.RenameGroup -> NameDialog(
      title = stringResource(R.string.rename),
      value = editor.text,
      label = stringResource(R.string.group_name),
      error = if (editor.error) stringResource(R.string.error_line_name) else null,
      onValue = { onEvent(BudgetEvent.GroupNameText(it)) },
      onSave = { onEvent(BudgetEvent.SaveGroupName) },
      onDismiss = { onEvent(BudgetEvent.DismissEditor) },
    )
    is Editor.ConfirmDeleteGroup -> AlertDialog(
      onDismissRequest = { onEvent(BudgetEvent.DismissEditor) },
      title = { Text(stringResource(R.string.delete_group_title, editor.name)) },
      text = { Text(stringResource(R.string.delete_group_body)) },
      confirmButton = { TextButton(onClick = { onEvent(BudgetEvent.ConfirmDeleteGroup) }) { Text(stringResource(R.string.delete)) } },
      dismissButton = { TextButton(onClick = { onEvent(BudgetEvent.DismissEditor) }) { Text(stringResource(R.string.cancel)) } },
    )
    Editor.ConfirmDeleteBudget -> AlertDialog(
      onDismissRequest = { onEvent(BudgetEvent.DismissEditor) },
      title = { Text(stringResource(R.string.delete_budget_title)) },
      text = { Text(stringResource(R.string.delete_budget_body)) },
      confirmButton = { TextButton(onClick = { onEvent(BudgetEvent.ConfirmDeleteBudget) }) { Text(stringResource(R.string.delete)) } },
      dismissButton = { TextButton(onClick = { onEvent(BudgetEvent.DismissEditor) }) { Text(stringResource(R.string.cancel)) } },
    )
    Editor.PickReleased -> DateDialog(
      initial = ui.releasedOn ?: LocalDate.now(),
      onConfirm = { onEvent(BudgetEvent.SetReleased(it)) },
      onClear = { onEvent(BudgetEvent.SetReleased(null)) },
      onDismiss = { onEvent(BudgetEvent.DismissEditor) },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LineSheet(draft: LineDraft, places: List<com.verseler.spendstash.domain.Place>, onEvent: (BudgetEvent) -> Unit) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(onDismissRequest = { onEvent(BudgetEvent.DismissEditor) }, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .imePadding()
        .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = stringResource(if (draft.id == null) R.string.new_line else R.string.edit_line),
        style = MaterialTheme.typography.titleMedium,
      )
      OutlinedTextField(
        value = draft.name,
        onValueChange = { onEvent(BudgetEvent.LineName(it)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.line_name)) },
        isError = draft.nameError,
        supportingText = if (draft.nameError) ({ Text(stringResource(R.string.error_line_name)) }) else null,
        singleLine = true,
      )
      OutlinedTextField(
        value = draft.expectedText,
        onValueChange = { onEvent(BudgetEvent.LineExpected(it)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.expected)) },
        isError = draft.expectedError,
        supportingText = if (draft.expectedError) ({ Text(stringResource(R.string.error_amount)) }) else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
      )
      OutlinedTextField(
        value = draft.actualText,
        onValueChange = { onEvent(BudgetEvent.LineActual(it)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.actual)) },
        placeholder = { Text(stringResource(R.string.optional)) },
        isError = draft.actualError,
        supportingText = if (draft.actualError) ({ Text(stringResource(R.string.error_amount)) }) else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
      )
      Text(stringResource(R.string.direction), style = MaterialTheme.typography.titleSmall)
      Choice(stringResource(R.string.direction_spend), draft.direction == Direction.SPEND) { onEvent(BudgetEvent.LineDirection(Direction.SPEND)) }
      Choice(stringResource(R.string.direction_set_aside), draft.direction == Direction.SET_ASIDE) { onEvent(BudgetEvent.LineDirection(Direction.SET_ASIDE)) }
      Text(stringResource(R.string.funded_by), style = MaterialTheme.typography.titleSmall)
      Choice(
        label = stringResource(R.string.fund_this_salary),
        selected = draft.fundedBy == FundedBy.SALARY,
        enabled = draft.direction != Direction.SET_ASIDE,
      ) { onEvent(BudgetEvent.LineFundedBy(FundedBy.SALARY)) }
      Choice(
        label = stringResource(R.string.fund_savings),
        selected = draft.fundedBy == FundedBy.SAVINGS,
        enabled = draft.direction != Direction.SET_ASIDE,
      ) { onEvent(BudgetEvent.LineFundedBy(FundedBy.SAVINGS)) }
      if (draft.direction == Direction.SET_ASIDE) {
        Text(stringResource(R.string.set_aside_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      PlaceMenu(draft = draft, places = places, onEvent = onEvent)
      if (draft.placeError) {
        Text(stringResource(R.string.error_pocket), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
      }
      if (draft.addingPlace) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = draft.newPlaceName,
            onValueChange = { onEvent(BudgetEvent.NewPlaceText(it)) },
            modifier = Modifier.weight(1f),
            label = { Text(stringResource(R.string.pocket_name)) },
            singleLine = true,
          )
          TextButton(onClick = { onEvent(BudgetEvent.SaveNewPlace) }) { Text(stringResource(R.string.add_group)) }
        }
      }
      Button(onClick = { onEvent(BudgetEvent.SaveLine) }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.save))
      }
      if (draft.id != null) {
        TextButton(onClick = { onEvent(BudgetEvent.DeleteLine) }, modifier = Modifier.fillMaxWidth()) {
          Text(stringResource(R.string.delete_line), color = MaterialTheme.colorScheme.error)
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaceMenu(draft: LineDraft, places: List<com.verseler.spendstash.domain.Place>, onEvent: (BudgetEvent) -> Unit) {
  var expanded by rememberSaveable { mutableStateOf(false) }
  val selected = places.firstOrNull { it.id == draft.placeId }?.name.orEmpty()
  ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
    OutlinedTextField(
      value = selected,
      onValueChange = {},
      readOnly = true,
      label = { Text(stringResource(R.string.pocket)) },
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
      modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
    )
    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      places.forEach { place ->
        DropdownMenuItem(
          text = { Text(place.name) },
          onClick = {
            expanded = false
            onEvent(BudgetEvent.LinePlace(place.id))
          },
        )
      }
      HorizontalDivider()
      DropdownMenuItem(
        text = { Text(stringResource(R.string.add_pocket)) },
        onClick = {
          expanded = false
          onEvent(BudgetEvent.StartAddPlace)
        },
      )
    }
  }
}

@Composable
private fun Choice(label: String, selected: Boolean, enabled: Boolean = true, onSelect: () -> Unit) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .clickable(enabled = enabled, role = Role.RadioButton, onClick = onSelect),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    RadioButton(selected = selected, onClick = null, enabled = enabled)
    Text(label, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PocketsSheet(editor: Editor.Pockets, places: List<com.verseler.spendstash.domain.Place>, onEvent: (BudgetEvent) -> Unit) {
  ModalBottomSheet(onDismissRequest = { onEvent(BudgetEvent.DismissEditor) }) {
    Column(
      modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(stringResource(R.string.pockets), style = MaterialTheme.typography.titleMedium)
      if (editor.adding) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = editor.newName,
            onValueChange = { onEvent(BudgetEvent.NewPlaceText(it)) },
            modifier = Modifier.weight(1f),
            label = { Text(stringResource(R.string.pocket_name)) },
            singleLine = true,
          )
          TextButton(onClick = { onEvent(BudgetEvent.SaveNewPlace) }) { Text(stringResource(R.string.add_group)) }
        }
      }
      places.forEach { place ->
        Row(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = place.name,
            modifier = Modifier.weight(1f).clickable { onEvent(BudgetEvent.StartRenamePlace(place.id)) },
            style = MaterialTheme.typography.bodyLarge,
          )
          IconButton(onClick = { onEvent(BudgetEvent.DeletePlace(place.id)) }) {
            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete_named, place.name))
          }
        }
      }
      TextButton(onClick = { onEvent(BudgetEvent.StartAddPlace) }) { Text(stringResource(R.string.add_pocket)) }
    }
  }
  val renaming = editor.renaming
  if (renaming != null) {
    NameDialog(
      title = stringResource(R.string.rename),
      value = renaming.text,
      label = stringResource(R.string.pocket_name),
      error = if (renaming.error) stringResource(R.string.error_line_name) else null,
      onValue = { onEvent(BudgetEvent.PlaceNameText(it)) },
      onSave = { onEvent(BudgetEvent.SavePlaceName) },
      onDismiss = { onEvent(BudgetEvent.CancelPlaceRename) },
    )
  }
}

@Composable
private fun NameDialog(
  title: String,
  value: String,
  label: String,
  error: String?,
  onValue: (String) -> Unit,
  onSave: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      OutlinedTextField(
        value = value,
        onValueChange = onValue,
        label = { Text(label) },
        isError = error != null,
        supportingText = if (error != null) ({ Text(error) }) else null,
        singleLine = true,
      )
    },
    confirmButton = { TextButton(onClick = onSave) { Text(stringResource(R.string.save)) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
  )
}
