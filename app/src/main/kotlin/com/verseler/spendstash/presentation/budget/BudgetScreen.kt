package com.verseler.spendstash.presentation.budget

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.verseler.spendstash.R
import com.verseler.spendstash.domain.formatDay
import com.verseler.spendstash.domain.formatPeso
import com.verseler.spendstash.presentation.common.LedgerAmounts
import com.verseler.spendstash.presentation.common.percentOrDash
import com.verseler.spendstash.presentation.common.pesoOrDash

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetScreen(
  ui: BudgetUi,
  snackbarHostState: SnackbarHostState,
  onEvent: (BudgetEvent) -> Unit,
  onBack: () -> Unit,
  onSummary: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var menuOpen by rememberSaveable { mutableStateOf(false) }
  Scaffold(
    modifier = modifier,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        title = { Text(ui.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
          }
        },
        actions = {
          TextButton(
            onClick = onSummary,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
          ) { Text(stringResource(R.string.summary)) }
          IconButton(onClick = { menuOpen = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.more))
          }
          DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
              text = { Text(stringResource(R.string.pockets)) },
              onClick = { menuOpen = false; onEvent(BudgetEvent.OpenPockets) },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.rename)) },
              onClick = { menuOpen = false; onEvent(BudgetEvent.StartRename) },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.delete_budget)) },
              onClick = { menuOpen = false; onEvent(BudgetEvent.AskDeleteBudget) },
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
  ) { padding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(padding),
      contentPadding = PaddingValues(bottom = 24.dp),
    ) {
      item(key = "header", contentType = "header") {
        BudgetHeader(ui = ui, onEvent = onEvent, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
      }
      ui.groups.forEach { group ->
        item(key = "group-${group.id}", contentType = "group") {
          GroupHeader(group = group, onEvent = onEvent)
        }
        items(items = group.lines, key = { it.id }, contentType = { "line" }) { line ->
          LineRow(line = line, onClick = { onEvent(BudgetEvent.EditLine(line.id)) })
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        item(key = "add-${group.id}", contentType = "add") {
          TextButton(
            onClick = { onEvent(BudgetEvent.AddLine(group.id)) },
            modifier = Modifier.padding(horizontal = 8.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
          ) { Text(stringResource(R.string.add_line)) }
        }
      }
      item(key = "new-group", contentType = "new-group") {
        NewGroupRow(name = ui.newGroupName, onEvent = onEvent, modifier = Modifier.padding(16.dp))
      }
    }
  }
  BudgetDialogs(ui = ui, onEvent = onEvent)
}

@Composable
private fun BudgetHeader(ui: BudgetUi, onEvent: (BudgetEvent) -> Unit, modifier: Modifier = Modifier) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Text(ui.periodLabel, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
      TextButton(onClick = { onEvent(BudgetEvent.PickReleased) }) {
        Text(
          text = ui.releasedOn?.let { stringResource(R.string.released, formatDay(it)) } ?: stringResource(R.string.not_released),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    SalaryField(
      label = stringResource(R.string.expected_salary),
      value = if (ui.salaryEdit.field == SalaryTarget.EXPECTED) ui.salaryEdit.text else formatPeso(ui.expectedSalary),
      emphasized = false,
      placeholder = "",
      onValueChange = { onEvent(BudgetEvent.SalaryText(it)) },
      onFocusChange = { onEvent(BudgetEvent.SalaryFocus(SalaryTarget.EXPECTED, it)) },
    )
    SalaryField(
      label = stringResource(R.string.actual_salary),
      value = if (ui.salaryEdit.field == SalaryTarget.ACTUAL) ui.salaryEdit.text else ui.actualSalary?.let { formatPeso(it) }.orEmpty(),
      emphasized = true,
      placeholder = stringResource(R.string.optional),
      onValueChange = { onEvent(BudgetEvent.SalaryText(it)) },
      onFocusChange = { onEvent(BudgetEvent.SalaryFocus(SalaryTarget.ACTUAL, it)) },
    )
    val leftOverDescription = stringResource(
      R.string.cd_left_over,
      pesoOrDash(ui.expectedLeftOver.amount),
      percentOrDash(ui.expectedLeftOver.percent),
      pesoOrDash(ui.actualLeftOver.amount),
      percentOrDash(ui.actualLeftOver.percent),
    )
    Row(
      modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = leftOverDescription },
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(stringResource(R.string.left_over), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
      LedgerAmounts(expected = ui.expectedLeftOver, actual = ui.actualLeftOver)
    }
    val savingsDescription = stringResource(
      R.string.cd_savings,
      formatPeso(ui.expectedSavings),
      formatPeso(ui.actualSavings),
    )
    Row(
      modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = savingsDescription },
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(stringResource(R.string.savings), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
      LedgerAmounts(
        expected = MoneyFigure(ui.expectedSavings, null, ui.expectedSavings < 0),
        actual = MoneyFigure(ui.actualSavings, null, ui.actualSavings < 0),
        showPercent = false,
      )
    }
  }
}

@Composable
private fun SalaryField(
  label: String,
  value: String,
  emphasized: Boolean,
  placeholder: String,
  onValueChange: (String) -> Unit,
  onFocusChange: (Boolean) -> Unit,
) {
  val focusManager = LocalFocusManager.current
  val primary = MaterialTheme.colorScheme.primary
  val quiet = MaterialTheme.colorScheme.onSurfaceVariant
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    modifier = Modifier.fillMaxWidth().onFocusChanged { onFocusChange(it.isFocused) },
    label = { Text(label) },
    placeholder = if (placeholder.isEmpty()) null else ({ Text(placeholder) }),
    singleLine = true,
    textStyle = if (emphasized) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.bodyLarge,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
    colors = OutlinedTextFieldDefaults.colors(
      focusedTextColor = if (emphasized) primary else quiet,
      unfocusedTextColor = if (emphasized) primary else quiet,
      focusedLabelColor = if (emphasized) primary else MaterialTheme.colorScheme.onSurface,
      unfocusedLabelColor = if (emphasized) primary else quiet,
      cursorColor = primary,
      focusedBorderColor = primary,
      unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    ),
  )
}

@Composable
private fun GroupHeader(group: GroupUi, onEvent: (BudgetEvent) -> Unit) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 64.dp)
      .padding(top = 8.dp)
      .background(MaterialTheme.colorScheme.surfaceContainerLow)
      .padding(start = 16.dp, end = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = group.name,
      modifier = Modifier
        .weight(1f)
        .clickable(role = Role.Button, onClick = { onEvent(BudgetEvent.StartRenameGroup(group.id)) })
        .semantics { heading() },
      style = MaterialTheme.typography.titleMedium,
    )
    IconButton(onClick = { onEvent(BudgetEvent.AskDeleteGroup(group.id)) }) {
      Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete_named, group.name))
    }
    LedgerAmounts(expected = group.expected, actual = group.actual, modifier = Modifier.padding(end = 8.dp))
  }
}

@Composable
private fun LineRow(line: LineUi, onClick: () -> Unit) {
  val direction = stringResource(if (line.direction == com.verseler.spendstash.domain.Direction.SET_ASIDE) R.string.direction_set_aside else R.string.direction_spend)
  val fund = stringResource(if (line.fundedBy == com.verseler.spendstash.domain.FundedBy.SAVINGS) R.string.fund_savings_word else R.string.fund_salary_word)
  val detail = stringResource(R.string.line_detail, direction, fund, line.placeName)
  val actualText = line.actual?.let { formatPeso(it) } ?: stringResource(R.string.dash)
  val description = stringResource(R.string.cd_line, line.name, detail, formatPeso(line.expected), actualText)
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 56.dp)
      .clickable(role = Role.Button, onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 8.dp)
      .clearAndSetSemantics { contentDescription = description },
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(line.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
      Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Column(horizontalAlignment = Alignment.End) {
      Text(formatPeso(line.expected), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, softWrap = false)
      Text(
        text = actualText,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = if (line.actual != null) FontWeight.SemiBold else FontWeight.Normal,
        color = if (line.actual != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        softWrap = false,
      )
    }
  }
}

@Composable
private fun NewGroupRow(name: String, onEvent: (BudgetEvent) -> Unit, modifier: Modifier = Modifier) {
  Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    OutlinedTextField(
      value = name,
      onValueChange = { onEvent(BudgetEvent.NewGroupText(it)) },
      modifier = Modifier.weight(1f),
      label = { Text(stringResource(R.string.group_name)) },
      singleLine = true,
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
      keyboardActions = KeyboardActions(onDone = { onEvent(BudgetEvent.AddGroup) }),
    )
    TextButton(
      onClick = { onEvent(BudgetEvent.AddGroup) },
      colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
    ) { Text(stringResource(R.string.add_group)) }
  }
}
