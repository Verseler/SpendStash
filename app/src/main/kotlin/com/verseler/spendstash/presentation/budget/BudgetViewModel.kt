package com.verseler.spendstash.presentation.budget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.verseler.spendstash.R
import com.verseler.spendstash.domain.Budget
import com.verseler.spendstash.domain.BudgetRepository
import com.verseler.spendstash.domain.Direction
import com.verseler.spendstash.domain.FundedBy
import com.verseler.spendstash.domain.LineWrite
import com.verseler.spendstash.domain.MonthHalf
import com.verseler.spendstash.domain.PeriodKind
import com.verseler.spendstash.domain.Place
import com.verseler.spendstash.domain.allocate
import com.verseler.spendstash.domain.daily
import com.verseler.spendstash.domain.defaultPlaceId
import com.verseler.spendstash.domain.formatEditable
import com.verseler.spendstash.domain.monthly
import com.verseler.spendstash.domain.nextPocketColor
import com.verseler.spendstash.domain.normalizedFund
import com.verseler.spendstash.domain.parseMoney
import com.verseler.spendstash.domain.range
import com.verseler.spendstash.domain.semiMonthly
import com.verseler.spendstash.domain.weekly
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

class BudgetViewModel(
  private val budgetId: String,
  private val repository: BudgetRepository,
) : ViewModel() {
  private val snapshot = MutableStateFlow<Pair<Budget?, List<Place>>?>(null)
  private val salaryEdit = MutableStateFlow(SalaryEdit())
  private val newGroupName = MutableStateFlow("")
  private val editor = MutableStateFlow<Editor>(Editor.None)
  private var latestBudget: Budget? = null
  private var latestPlaces: List<Place> = emptyList()

  private val _effects = Channel<BudgetEffect>(Channel.BUFFERED)
  val effects: Flow<BudgetEffect> = _effects.receiveAsFlow()

  val state: StateFlow<BudgetScreenState> = combine(
    snapshot,
    salaryEdit,
    newGroupName,
    editor,
  ) { snap, salary, groupName, currentEditor ->
    val (budget, places) = snap ?: return@combine BudgetScreenState.Loading
    if (budget == null) {
      BudgetScreenState.Missing
    } else {
      BudgetScreenState.Ready(budget.toUi(allocate(budget), places, salary, groupName, currentEditor))
    }
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetScreenState.Loading)

  init {
    viewModelScope.launch {
      combine(repository.observeBudget(budgetId), repository.observePlaces()) { budget, places ->
        budget to places
      }.collect { (budget, places) ->
        latestBudget = budget
        latestPlaces = places
        snapshot.update { budget to places }
      }
    }
  }

  fun onEvent(event: BudgetEvent) {
    when (event) {
      is BudgetEvent.SalaryFocus -> onSalaryFocus(event.focused)
      is BudgetEvent.SalaryText -> salaryEdit.update { it.copy(text = event.text) }
      BudgetEvent.PickReleased -> editor.update { Editor.PickReleased }
      is BudgetEvent.SetReleased -> setReleased(event.day)
      BudgetEvent.DismissEditor -> editor.update { Editor.None }
      BudgetEvent.StartDetails -> startDetails()
      is BudgetEvent.DetailsTitle -> updateDetails { it.copy(title = event.text, titleError = false) }
      is BudgetEvent.DetailsKind -> updateDetails { it.copy(kind = event.kind, rangeError = false) }
      is BudgetEvent.DetailsHalf -> updateDetails { it.copy(half = event.half) }
      is BudgetEvent.DetailsAnchor -> updateDetails { it.copy(anchorEpochDay = event.day.toEpochDay(), picking = null, rangeError = false) }
      is BudgetEvent.DetailsRangeEnd -> updateDetails { it.copy(rangeEndEpochDay = event.day.toEpochDay(), picking = null, rangeError = false) }
      is BudgetEvent.DetailsPick -> updateDetails { it.copy(picking = event.target) }
      BudgetEvent.SaveDetails -> saveDetails()
      BudgetEvent.OpenPockets -> editor.update { Editor.Pockets() }
      BudgetEvent.AskDeleteBudget -> editor.update { Editor.ConfirmDeleteBudget }
      BudgetEvent.ConfirmDeleteBudget -> launchWrite {
        repository.deleteBudget(budgetId)
        editor.update { Editor.None }
      }
      is BudgetEvent.NewGroupText -> newGroupName.update { event.text }
      BudgetEvent.AddGroup -> addGroup()
      is BudgetEvent.StartRenameGroup -> startRenameGroup(event.groupId)
      is BudgetEvent.GroupNameText -> editor.update { current ->
        if (current is Editor.RenameGroup) current.copy(text = event.text, error = false) else current
      }
      BudgetEvent.SaveGroupName -> saveGroupName()
      is BudgetEvent.AskDeleteGroup -> askDeleteGroup(event.groupId)
      BudgetEvent.ConfirmDeleteGroup -> confirmDeleteGroup()
      is BudgetEvent.AddLine -> addLine(event.groupId)
      is BudgetEvent.EditLine -> editLine(event.lineId)
      is BudgetEvent.LineName -> updateLine { it.copy(name = event.text, nameError = false) }
      is BudgetEvent.LineAmount -> updateLine { it.copy(amountText = event.text, amountError = false) }
      is BudgetEvent.LineDirection -> updateLine {
        it.copy(direction = event.direction, fundedBy = normalizedFund(event.direction, it.fundedBy))
      }
      is BudgetEvent.LineFundedBy -> updateLine {
        if (it.direction == Direction.SET_ASIDE) it else it.copy(fundedBy = event.fundedBy)
      }
      is BudgetEvent.LinePlace -> updateLine { it.copy(placeId = event.placeId, placeError = false, addingPlace = false) }
      BudgetEvent.StartAddPlace -> editor.update { current ->
        val color = nextPocketColor(latestPlaces.map { it.color })
        when (current) {
          is Editor.Line -> Editor.Line(current.draft.copy(addingPlace = true, newPlaceColor = color))
          is Editor.Pockets -> current.copy(adding = true, newColor = color)
          else -> current
        }
      }
      is BudgetEvent.NewPlaceText -> editor.update { current ->
        when (current) {
          is Editor.Line -> Editor.Line(current.draft.copy(newPlaceName = event.text, placeError = false))
          is Editor.Pockets -> current.copy(newName = event.text)
          else -> current
        }
      }
      BudgetEvent.SaveNewPlace -> saveNewPlace()
      BudgetEvent.SaveLine -> saveLine()
      BudgetEvent.DeleteLine -> deleteLine()
      is BudgetEvent.StartRenamePlace -> startRenamePlace(event.placeId)
      is BudgetEvent.PlaceNameText -> editor.update { current ->
        if (current is Editor.Pockets && current.renaming != null) {
          current.copy(renaming = current.renaming.copy(text = event.text, error = false))
        } else {
          current
        }
      }
      BudgetEvent.SavePlaceName -> savePlaceName()
      BudgetEvent.CancelPlaceRename -> editor.update { current ->
        if (current is Editor.Pockets) current.copy(renaming = null) else current
      }
      is BudgetEvent.DeletePlace -> deletePlace(event.placeId)
      is BudgetEvent.NewPlaceColor -> editor.update { current ->
        when (current) {
          is Editor.Line -> Editor.Line(current.draft.copy(newPlaceColor = event.color))
          is Editor.Pockets -> current.copy(newColor = event.color)
          else -> current
        }
      }
      is BudgetEvent.PlaceColor -> editor.update { current ->
        if (current is Editor.Pockets && current.renaming != null) {
          current.copy(renaming = current.renaming.copy(color = event.color))
        } else {
          current
        }
      }
    }
  }

  private fun onSalaryFocus(focused: Boolean) {
    if (focused) {
      val budget = latestBudget ?: return
      salaryEdit.update { SalaryEdit(editing = true, text = budget.salary?.let { formatEditable(it) }.orEmpty()) }
    } else if (salaryEdit.value.editing) {
      commitSalary()
    }
  }

  private fun commitSalary() {
    val text = salaryEdit.value.text
    val budget = latestBudget ?: return
    viewModelScope.launch {
      if (text.isBlank()) {
        if (budget.salary != null) repository.updateSalary(budget.id, null)
      } else {
        val parsed = parseMoney(text)
        if (parsed == null) {
          _effects.send(BudgetEffect.Message(R.string.error_amount))
        } else if (parsed != budget.salary) {
          repository.updateSalary(budget.id, parsed)
        }
      }
      salaryEdit.update { current -> if (current.editing) SalaryEdit() else current }
    }
  }

  private fun setReleased(day: LocalDate?) {
    launchWrite {
      repository.updateReleased(budgetId, day)
      editor.update { Editor.None }
    }
  }

  private fun startDetails() {
    val budget = latestBudget ?: return
    val period = budget.period
    editor.update {
      Editor.Details(
        title = budget.title,
        kind = period.kind,
        anchorEpochDay = period.start.toEpochDay(),
        half = if (period.kind == PeriodKind.SEMI_MONTHLY && period.start.dayOfMonth > 15) MonthHalf.SECOND else MonthHalf.FIRST,
        rangeEndEpochDay = period.end.toEpochDay(),
      )
    }
  }

  private fun saveDetails() {
    val current = editor.value as? Editor.Details ?: return
    val title = current.title.trim()
    val anchor = LocalDate.ofEpochDay(current.anchorEpochDay)
    val end = LocalDate.ofEpochDay(current.rangeEndEpochDay)
    val period = when (current.kind) {
      PeriodKind.MONTHLY -> monthly(YearMonth.from(anchor))
      PeriodKind.SEMI_MONTHLY -> semiMonthly(YearMonth.from(anchor), current.half)
      PeriodKind.WEEKLY -> weekly(anchor)
      PeriodKind.DAILY -> daily(anchor)
      PeriodKind.RANGE -> range(anchor, end)
    }
    if (title.isEmpty() || period == null) {
      editor.update { draft ->
        if (draft is Editor.Details) draft.copy(titleError = title.isEmpty(), rangeError = period == null) else draft
      }
      return
    }
    launchWrite {
      repository.updateTitle(budgetId, title)
      repository.updatePeriod(budgetId, period)
      editor.update { Editor.None }
    }
  }

  private fun updateDetails(block: (Editor.Details) -> Editor.Details) {
    editor.update { current -> if (current is Editor.Details) block(current) else current }
  }

  private fun addGroup() {
    val name = newGroupName.value.trim()
    if (name.isEmpty()) return
    launchWrite {
      repository.addGroup(budgetId, name)
      newGroupName.update { "" }
    }
  }

  private fun startRenameGroup(groupId: String) {
    val group = latestBudget?.groups?.firstOrNull { it.id == groupId } ?: return
    editor.update { Editor.RenameGroup(group.id, group.name) }
  }

  private fun saveGroupName() {
    val current = editor.value as? Editor.RenameGroup ?: return
    val name = current.text.trim()
    if (name.isEmpty()) {
      editor.update { current.copy(error = true) }
      return
    }
    launchWrite {
      repository.renameGroup(current.groupId, name)
      editor.update { Editor.None }
    }
  }

  private fun askDeleteGroup(groupId: String) {
    val group = latestBudget?.groups?.firstOrNull { it.id == groupId } ?: return
    editor.update { Editor.ConfirmDeleteGroup(group.id, group.name) }
  }

  private fun confirmDeleteGroup() {
    val current = editor.value as? Editor.ConfirmDeleteGroup ?: return
    launchWrite {
      repository.deleteGroup(current.groupId)
      editor.update { Editor.None }
    }
  }

  private fun addLine(groupId: String) {
    val group = latestBudget?.groups?.firstOrNull { it.id == groupId } ?: return
    editor.update {
      Editor.Line(
        LineDraft(
          id = null,
          groupId = group.id,
          name = "",
          amountText = "",
          direction = if (group.newLineIsSetAside) Direction.SET_ASIDE else Direction.SPEND,
          fundedBy = FundedBy.SALARY,
          placeId = defaultPlaceId(latestPlaces).orEmpty(),
          addingPlace = latestPlaces.isEmpty(),
        ),
      )
    }
  }

  private fun editLine(lineId: String) {
    val line = latestBudget?.groups?.flatMap { it.lines }?.firstOrNull { it.id == lineId } ?: return
    val groupId = latestBudget?.groups?.firstOrNull { group -> group.lines.any { it.id == lineId } }?.id ?: return
    editor.update {
      Editor.Line(
        LineDraft(
          id = line.id,
          groupId = groupId,
          name = line.name,
          amountText = formatEditable(line.amount),
          direction = line.direction,
          fundedBy = normalizedFund(line.direction, line.fundedBy),
          placeId = line.placeId,
        ),
      )
    }
  }

  private fun saveLine() {
    val draft = (editor.value as? Editor.Line)?.draft ?: return
    val name = draft.name.trim()
    val amount = parseMoney(draft.amountText)
    val placeError = draft.placeId.isBlank()
    if (name.isEmpty() || amount == null || placeError) {
      updateLine {
        it.copy(
          nameError = name.isEmpty(),
          amountError = amount == null,
          placeError = placeError,
          addingPlace = placeError && latestPlaces.isEmpty() || it.addingPlace,
        )
      }
      return
    }
    val write = LineWrite(name, amount, draft.direction, draft.fundedBy, draft.placeId)
    launchWrite {
      if (draft.id == null) repository.addLine(budgetId, draft.groupId, write)
      else repository.updateLine(draft.id, write)
      editor.update { Editor.None }
    }
  }

  private fun deleteLine() {
    val id = (editor.value as? Editor.Line)?.draft?.id ?: return
    launchWrite {
      repository.deleteLine(id)
      editor.update { Editor.None }
    }
  }

  private fun saveNewPlace() {
    when (val current = editor.value) {
      is Editor.Line -> launchWrite {
        val id = repository.addPlace(current.draft.newPlaceName, current.draft.newPlaceColor)
        if (id == null) updateLine { it.copy(placeError = true) }
        else updateLine { it.copy(placeId = id, addingPlace = false, newPlaceName = "", placeError = false) }
      }
      is Editor.Pockets -> launchWrite {
        if (repository.addPlace(current.newName, current.newColor) != null) {
          editor.update { pockets ->
            if (pockets is Editor.Pockets) pockets.copy(adding = false, newName = "") else pockets
          }
        }
      }
      else -> Unit
    }
  }

  private fun startRenamePlace(placeId: String) {
    val place = latestPlaces.firstOrNull { it.id == placeId } ?: return
    editor.update { current ->
      if (current is Editor.Pockets) current.copy(renaming = PlaceRename(place.id, place.name, place.color)) else current
    }
  }

  private fun savePlaceName() {
    val renaming = (editor.value as? Editor.Pockets)?.renaming ?: return
    val name = renaming.text.trim()
    if (name.isEmpty()) {
      editor.update { current ->
        if (current is Editor.Pockets && current.renaming != null) {
          current.copy(renaming = current.renaming.copy(error = true))
        } else {
          current
        }
      }
      return
    }
    launchWrite {
      repository.renamePlace(renaming.id, name, renaming.color)
      editor.update { current ->
        if (current is Editor.Pockets) current.copy(renaming = null) else current
      }
    }
  }

  private fun deletePlace(placeId: String) {
    launchWrite {
      if (!repository.deletePlace(placeId)) {
        _effects.send(BudgetEffect.Message(R.string.error_place_used))
      }
    }
  }

  private fun updateLine(block: (LineDraft) -> LineDraft) {
    editor.update { current ->
      if (current is Editor.Line) Editor.Line(block(current.draft)) else current
    }
  }

  private fun launchWrite(block: suspend () -> Unit) {
    viewModelScope.launch {
      runCatching { block() }.onFailure {
        _effects.send(BudgetEffect.Message(R.string.error_save))
      }
    }
  }
}
