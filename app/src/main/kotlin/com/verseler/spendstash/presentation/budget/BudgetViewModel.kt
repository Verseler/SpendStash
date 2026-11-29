package com.verseler.spendstash.presentation.budget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.verseler.spendstash.R
import com.verseler.spendstash.domain.Budget
import com.verseler.spendstash.domain.BudgetRepository
import com.verseler.spendstash.domain.Direction
import com.verseler.spendstash.domain.FundedBy
import com.verseler.spendstash.domain.LineWrite
import com.verseler.spendstash.domain.Place
import com.verseler.spendstash.domain.allocate
import com.verseler.spendstash.domain.defaultPlaceId
import com.verseler.spendstash.domain.formatEditable
import com.verseler.spendstash.domain.normalizedFund
import com.verseler.spendstash.domain.parseMoney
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
      is BudgetEvent.SalaryFocus -> onSalaryFocus(event.field, event.focused)
      is BudgetEvent.SalaryText -> salaryEdit.update { it.copy(text = event.text) }
      BudgetEvent.PickReleased -> editor.update { Editor.PickReleased }
      is BudgetEvent.SetReleased -> setReleased(event.day)
      BudgetEvent.DismissEditor -> editor.update { Editor.None }
      BudgetEvent.StartRename -> editor.update { Editor.RenameBudget(latestBudget?.title.orEmpty()) }
      is BudgetEvent.TitleText -> editor.update { current ->
        if (current is Editor.RenameBudget) current.copy(text = event.text, error = false) else current
      }
      BudgetEvent.SaveTitle -> saveTitle()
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
      is BudgetEvent.LineExpected -> updateLine { it.copy(expectedText = event.text, expectedError = false) }
      is BudgetEvent.LineActual -> updateLine { it.copy(actualText = event.text, actualError = false) }
      is BudgetEvent.LineDirection -> updateLine {
        it.copy(direction = event.direction, fundedBy = normalizedFund(event.direction, it.fundedBy))
      }
      is BudgetEvent.LineFundedBy -> updateLine {
        if (it.direction == Direction.SET_ASIDE) it else it.copy(fundedBy = event.fundedBy)
      }
      is BudgetEvent.LinePlace -> updateLine { it.copy(placeId = event.placeId, placeError = false, addingPlace = false) }
      BudgetEvent.StartAddPlace -> editor.update { current ->
        when (current) {
          is Editor.Line -> Editor.Line(current.draft.copy(addingPlace = true))
          is Editor.Pockets -> current.copy(adding = true)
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
    }
  }

  private fun onSalaryFocus(field: SalaryTarget, focused: Boolean) {
    if (focused) {
      val budget = latestBudget ?: return
      val previous = salaryEdit.value.field
      if (previous != null && previous != field) commitSalary(previous)
      salaryEdit.update {
        SalaryEdit(
          field = field,
          text = when (field) {
            SalaryTarget.EXPECTED -> formatEditable(budget.expectedSalary)
            SalaryTarget.ACTUAL -> budget.actualSalary?.let { formatEditable(it) }.orEmpty()
          },
        )
      }
    } else if (salaryEdit.value.field == field) {
      commitSalary(field)
    }
  }

  private fun commitSalary(field: SalaryTarget) {
    val text = salaryEdit.value.text
    val budget = latestBudget ?: return
    viewModelScope.launch {
      when (field) {
        SalaryTarget.EXPECTED -> {
          val parsed = parseMoney(text)
          if (parsed == null) {
            _effects.send(BudgetEffect.Message(R.string.error_amount))
          } else if (parsed != budget.expectedSalary) {
            repository.updateExpectedSalary(budget.id, parsed)
          }
        }
        SalaryTarget.ACTUAL -> {
          if (text.isBlank()) {
            if (budget.actualSalary != null) repository.updateActualSalary(budget.id, null)
          } else {
            val parsed = parseMoney(text)
            if (parsed == null) {
              _effects.send(BudgetEffect.Message(R.string.error_amount))
            } else if (parsed != budget.actualSalary) {
              repository.updateActualSalary(budget.id, parsed)
            }
          }
        }
      }
      salaryEdit.update { current -> if (current.field == field) SalaryEdit() else current }
    }
  }

  private fun setReleased(day: java.time.LocalDate?) {
    launchWrite {
      repository.updateReleased(budgetId, day)
      editor.update { Editor.None }
    }
  }

  private fun saveTitle() {
    val current = editor.value as? Editor.RenameBudget ?: return
    val title = current.text.trim()
    if (title.isEmpty()) {
      editor.update { current.copy(error = true) }
      return
    }
    launchWrite {
      repository.updateTitle(budgetId, title)
      editor.update { Editor.None }
    }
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
          expectedText = "",
          actualText = "",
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
          expectedText = formatEditable(line.expected),
          actualText = line.actual?.let { formatEditable(it) }.orEmpty(),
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
    val expected = parseMoney(draft.expectedText)
    val actual = if (draft.actualText.isBlank()) null else parseMoney(draft.actualText)
    val actualError = draft.actualText.isNotBlank() && actual == null
    val placeError = draft.placeId.isBlank()
    if (name.isEmpty() || expected == null || actualError || placeError) {
      updateLine {
        it.copy(
          nameError = name.isEmpty(),
          expectedError = expected == null,
          actualError = actualError,
          placeError = placeError,
          addingPlace = placeError && latestPlaces.isEmpty() || it.addingPlace,
        )
      }
      return
    }
    val write = LineWrite(name, expected, actual, draft.direction, draft.fundedBy, draft.placeId)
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
        val id = repository.addPlace(current.draft.newPlaceName)
        if (id == null) updateLine { it.copy(placeError = true) }
        else updateLine { it.copy(placeId = id, addingPlace = false, newPlaceName = "", placeError = false) }
      }
      is Editor.Pockets -> launchWrite {
        if (repository.addPlace(current.newName) != null) {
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
      if (current is Editor.Pockets) current.copy(renaming = PlaceRename(place.id, place.name)) else current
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
      repository.renamePlace(renaming.id, name)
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
