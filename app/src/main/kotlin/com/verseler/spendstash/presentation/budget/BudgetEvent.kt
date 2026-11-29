package com.verseler.spendstash.presentation.budget

import com.verseler.spendstash.domain.Direction
import com.verseler.spendstash.domain.FundedBy
import java.time.LocalDate

sealed interface BudgetEvent {
  data class SalaryFocus(val field: SalaryTarget, val focused: Boolean) : BudgetEvent
  data class SalaryText(val text: String) : BudgetEvent
  data object PickReleased : BudgetEvent
  data class SetReleased(val day: LocalDate?) : BudgetEvent
  data object DismissEditor : BudgetEvent
  data object StartRename : BudgetEvent
  data class TitleText(val text: String) : BudgetEvent
  data object SaveTitle : BudgetEvent
  data object OpenPockets : BudgetEvent
  data object AskDeleteBudget : BudgetEvent
  data object ConfirmDeleteBudget : BudgetEvent
  data class NewGroupText(val text: String) : BudgetEvent
  data object AddGroup : BudgetEvent
  data class StartRenameGroup(val groupId: String) : BudgetEvent
  data class GroupNameText(val text: String) : BudgetEvent
  data object SaveGroupName : BudgetEvent
  data class AskDeleteGroup(val groupId: String) : BudgetEvent
  data object ConfirmDeleteGroup : BudgetEvent
  data class AddLine(val groupId: String) : BudgetEvent
  data class EditLine(val lineId: String) : BudgetEvent
  data class LineName(val text: String) : BudgetEvent
  data class LineExpected(val text: String) : BudgetEvent
  data class LineActual(val text: String) : BudgetEvent
  data class LineDirection(val direction: Direction) : BudgetEvent
  data class LineFundedBy(val fundedBy: FundedBy) : BudgetEvent
  data class LinePlace(val placeId: String) : BudgetEvent
  data object StartAddPlace : BudgetEvent
  data class NewPlaceText(val text: String) : BudgetEvent
  data object SaveNewPlace : BudgetEvent
  data object SaveLine : BudgetEvent
  data object DeleteLine : BudgetEvent
  data class StartRenamePlace(val placeId: String) : BudgetEvent
  data class PlaceNameText(val text: String) : BudgetEvent
  data object SavePlaceName : BudgetEvent
  data object CancelPlaceRename : BudgetEvent
  data class DeletePlace(val placeId: String) : BudgetEvent
}
