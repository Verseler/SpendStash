package com.verseler.spendstash.presentation.create

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.verseler.spendstash.R
import com.verseler.spendstash.domain.BudgetRepository
import com.verseler.spendstash.domain.MonthHalf
import com.verseler.spendstash.domain.PeriodKind
import com.verseler.spendstash.domain.daily
import com.verseler.spendstash.domain.describeDraft
import com.verseler.spendstash.domain.formatDay
import com.verseler.spendstash.domain.monthly
import com.verseler.spendstash.domain.parseMoney
import com.verseler.spendstash.domain.range
import com.verseler.spendstash.domain.semiMonthly
import com.verseler.spendstash.domain.weekly
import com.verseler.spendstash.presentation.common.DateDialog
import com.verseler.spendstash.presentation.spendStashRepository
import com.verseler.spendstash.presentation.theme.ButtonShape
import com.verseler.spendstash.presentation.theme.FieldShape
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

enum class PickTarget { ANCHOR, END }

data class CreateBudgetState(
  val title: String = "",
  val titleError: Boolean = false,
  val kind: PeriodKind = PeriodKind.MONTHLY,
  val anchorEpochDay: Long = LocalDate.now().toEpochDay(),
  val half: MonthHalf = MonthHalf.FIRST,
  val rangeEndEpochDay: Long = LocalDate.now().toEpochDay(),
  val rangeError: Boolean = false,
  val expectedText: String = "",
  val expectedError: Boolean = false,
  val picking: PickTarget? = null,
  val copiesPrevious: Boolean = false,
)

sealed interface CreateEvent {
  data class Title(val text: String) : CreateEvent
  data class Kind(val kind: PeriodKind) : CreateEvent
  data class Anchor(val day: LocalDate) : CreateEvent
  data class Half(val half: MonthHalf) : CreateEvent
  data class RangeEnd(val day: LocalDate) : CreateEvent
  data class Expected(val text: String) : CreateEvent
  data class Pick(val target: PickTarget?) : CreateEvent
  data class Save(val expenseGroup: String, val savingsGroup: String) : CreateEvent
}

sealed interface CreateEffect {
  data class Open(val id: String) : CreateEffect
}

class CreateBudgetViewModel(private val repository: BudgetRepository) : ViewModel() {
  private val _state = MutableStateFlow(CreateBudgetState())
  val state = combine(_state, repository.observeBudgets().map { it.isNotEmpty() }) { draft, copiesPrevious ->
    draft.copy(copiesPrevious = copiesPrevious)
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CreateBudgetState())
  private val _effects = Channel<CreateEffect>(Channel.BUFFERED)
  val effects = _effects.receiveAsFlow()

  fun onEvent(event: CreateEvent) {
    when (event) {
      is CreateEvent.Title -> _state.update { it.copy(title = event.text, titleError = false) }
      is CreateEvent.Kind -> _state.update { it.copy(kind = event.kind, rangeError = false) }
      is CreateEvent.Anchor -> _state.update { it.copy(anchorEpochDay = event.day.toEpochDay(), picking = null, rangeError = false) }
      is CreateEvent.Half -> _state.update { it.copy(half = event.half) }
      is CreateEvent.RangeEnd -> _state.update { it.copy(rangeEndEpochDay = event.day.toEpochDay(), picking = null, rangeError = false) }
      is CreateEvent.Expected -> _state.update { it.copy(expectedText = event.text, expectedError = false) }
      is CreateEvent.Pick -> _state.update { it.copy(picking = event.target) }
      is CreateEvent.Save -> save(event.expenseGroup, event.savingsGroup)
    }
  }

  private fun save(expenseGroup: String, savingsGroup: String) {
    val current = _state.value
    val title = current.title.trim()
    val salary = parseMoney(current.expectedText)
    val anchor = LocalDate.ofEpochDay(current.anchorEpochDay)
    val end = LocalDate.ofEpochDay(current.rangeEndEpochDay)
    val period = when (current.kind) {
      PeriodKind.MONTHLY -> monthly(YearMonth.from(anchor))
      PeriodKind.SEMI_MONTHLY -> semiMonthly(YearMonth.from(anchor), current.half)
      PeriodKind.WEEKLY -> weekly(anchor)
      PeriodKind.DAILY -> daily(anchor)
      PeriodKind.RANGE -> range(anchor, end)
    }
    if (title.isEmpty() || salary == null || period == null) {
      _state.update {
        it.copy(titleError = title.isEmpty(), expectedError = salary == null, rangeError = period == null)
      }
      return
    }
    viewModelScope.launch {
      val id = repository.createBudget(title, period, salary, expenseGroup, savingsGroup)
      _effects.send(CreateEffect.Open(id))
    }
  }
}

@Composable
fun CreateBudgetRoute(onBack: () -> Unit, onCreated: (String) -> Unit) {
  val repository = spendStashRepository()
  val viewModel = viewModel { CreateBudgetViewModel(repository) }
  val state by viewModel.state.collectAsStateWithLifecycle()
  val onEvent = remember(viewModel) { { event: CreateEvent -> viewModel.onEvent(event) } }
  LaunchedEffect(viewModel) {
    viewModel.effects.collect { effect ->
      when (effect) {
        is CreateEffect.Open -> onCreated(effect.id)
      }
    }
  }
  CreateBudgetScreen(state = state, onEvent = onEvent, onBack = onBack)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateBudgetScreen(
  state: CreateBudgetState,
  onEvent: (CreateEvent) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val anchor = LocalDate.ofEpochDay(state.anchorEpochDay)
  val preview = describeDraft(state.kind, anchor, state.half, LocalDate.ofEpochDay(state.rangeEndEpochDay))
  Scaffold(
    modifier = modifier,
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        title = { Text(stringResource(R.string.new_budget)) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    bottomBar = {
      val expenses = stringResource(R.string.group_expenses)
      val savings = stringResource(R.string.group_savings)
      Button(
        onClick = { onEvent(CreateEvent.Save(expenses, savings)) },
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        shape = ButtonShape,
      ) { Text(stringResource(R.string.create_budget)) }
    },
  ) { padding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      OutlinedTextField(
        value = state.title,
        onValueChange = { onEvent(CreateEvent.Title(it)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.budget_title)) },
        isError = state.titleError,
        supportingText = if (state.titleError) ({ Text(stringResource(R.string.error_title)) }) else null,
        shape = FieldShape,
        singleLine = true,
      )
      if (state.copiesPrevious) {
        Text(
          text = stringResource(R.string.copy_hint),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(bottom = 8.dp),
        )
      }
      PeriodKind.entries.forEach { kind ->
        Choice(label = kind.label(), selected = state.kind == kind) { onEvent(CreateEvent.Kind(kind)) }
      }
      AnimatedContent(
        targetState = state.kind,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "period",
      ) { kind ->
        PeriodFields(kind = kind, state = state, anchor = anchor, onEvent = onEvent)
      }
      if (state.rangeError) {
        Text(stringResource(R.string.error_range), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
      }
      if (preview != null) {
        Text(preview, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 8.dp))
      }
      OutlinedTextField(
        value = state.expectedText,
        onValueChange = { onEvent(CreateEvent.Expected(it)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.expected_salary)) },
        isError = state.expectedError,
        supportingText = if (state.expectedError) ({ Text(stringResource(R.string.error_amount)) }) else null,
        shape = FieldShape,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
      )
    }
  }
  when (state.picking) {
    PickTarget.ANCHOR -> DateDialog(
      initial = anchor,
      onConfirm = { onEvent(CreateEvent.Anchor(it)) },
      onDismiss = { onEvent(CreateEvent.Pick(null)) },
    )
    PickTarget.END -> DateDialog(
      initial = LocalDate.ofEpochDay(state.rangeEndEpochDay),
      onConfirm = { onEvent(CreateEvent.RangeEnd(it)) },
      onDismiss = { onEvent(CreateEvent.Pick(null)) },
    )
    null -> Unit
  }
}

@Composable
private fun PeriodFields(kind: PeriodKind, state: CreateBudgetState, anchor: LocalDate, onEvent: (CreateEvent) -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
    when (kind) {
      PeriodKind.SEMI_MONTHLY -> {
        DateButton(stringResource(R.string.pick_date), formatDay(anchor)) { onEvent(CreateEvent.Pick(PickTarget.ANCHOR)) }
        Choice(stringResource(R.string.half_first), state.half == MonthHalf.FIRST) { onEvent(CreateEvent.Half(MonthHalf.FIRST)) }
        Choice(stringResource(R.string.half_second), state.half == MonthHalf.SECOND) { onEvent(CreateEvent.Half(MonthHalf.SECOND)) }
      }
      PeriodKind.RANGE -> {
        DateButton(stringResource(R.string.range_start), formatDay(anchor)) { onEvent(CreateEvent.Pick(PickTarget.ANCHOR)) }
        DateButton(stringResource(R.string.range_end), formatDay(LocalDate.ofEpochDay(state.rangeEndEpochDay))) { onEvent(CreateEvent.Pick(PickTarget.END)) }
      }
      else -> DateButton(stringResource(R.string.pick_date), formatDay(anchor)) { onEvent(CreateEvent.Pick(PickTarget.ANCHOR)) }
    }
  }
}

@Composable
private fun DateButton(label: String, value: String, onClick: () -> Unit) {
  OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
    Text("$label  $value")
  }
}

@Composable
private fun Choice(label: String, selected: Boolean, onSelect: () -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.RadioButton, onClick = onSelect),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    RadioButton(selected = selected, onClick = null)
    Text(label, style = MaterialTheme.typography.bodyLarge)
  }
}

@Composable
private fun PeriodKind.label(): String = when (this) {
  PeriodKind.MONTHLY -> stringResource(R.string.period_monthly)
  PeriodKind.SEMI_MONTHLY -> stringResource(R.string.period_semi)
  PeriodKind.WEEKLY -> stringResource(R.string.period_weekly)
  PeriodKind.DAILY -> stringResource(R.string.period_daily)
  PeriodKind.RANGE -> stringResource(R.string.period_range)
}
