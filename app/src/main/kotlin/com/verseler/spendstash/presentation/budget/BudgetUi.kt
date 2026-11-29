package com.verseler.spendstash.presentation.budget

import androidx.compose.runtime.Immutable
import com.verseler.spendstash.domain.Allocation
import com.verseler.spendstash.domain.Budget
import com.verseler.spendstash.domain.Direction
import com.verseler.spendstash.domain.Figure
import com.verseler.spendstash.domain.FundedBy
import com.verseler.spendstash.domain.MonthHalf
import com.verseler.spendstash.domain.PeriodKind
import com.verseler.spendstash.domain.Place
import com.verseler.spendstash.domain.label
import com.verseler.spendstash.domain.savingsNow
import java.time.LocalDate

enum class DetailPick { ANCHOR, END }

@Immutable
data class SalaryEdit(val editing: Boolean = false, val text: String = "")

@Immutable
data class MoneyFigure(val amount: Long?, val percent: Double?, val alert: Boolean)

@Immutable
data class LineUi(
  val id: String,
  val groupId: String,
  val name: String,
  val direction: Direction,
  val fundedBy: FundedBy,
  val placeId: String,
  val placeName: String,
  val amount: Long,
)

@Immutable
data class GroupUi(
  val id: String,
  val name: String,
  val newLineIsSetAside: Boolean,
  val figure: MoneyFigure,
  val lines: List<LineUi>,
)

@Immutable
data class LineDraft(
  val id: String?,
  val groupId: String,
  val name: String,
  val amountText: String,
  val direction: Direction,
  val fundedBy: FundedBy,
  val placeId: String,
  val addingPlace: Boolean = false,
  val newPlaceName: String = "",
  val newPlaceColor: Int = 0,
  val nameError: Boolean = false,
  val amountError: Boolean = false,
  val placeError: Boolean = false,
)

@Immutable
data class PlaceRename(val id: String, val text: String, val color: Int, val error: Boolean = false)

@Immutable
sealed interface Editor {
  data object None : Editor
  data class Line(val draft: LineDraft) : Editor
  data class Pockets(
    val renaming: PlaceRename? = null,
    val adding: Boolean = false,
    val newName: String = "",
    val newColor: Int = 0,
  ) : Editor
  data class Details(
    val title: String,
    val kind: PeriodKind,
    val anchorEpochDay: Long,
    val half: MonthHalf,
    val rangeEndEpochDay: Long,
    val titleError: Boolean = false,
    val rangeError: Boolean = false,
    val picking: DetailPick? = null,
  ) : Editor
  data class RenameGroup(val groupId: String, val text: String, val error: Boolean = false) : Editor
  data class ConfirmDeleteGroup(val groupId: String, val name: String) : Editor
  data object ConfirmDeleteBudget : Editor
  data object PickReleased : Editor
}

@Immutable
data class BudgetUi(
  val budgetId: String,
  val title: String,
  val periodLabel: String,
  val releasedOn: LocalDate?,
  val salary: Long?,
  val salaryEdit: SalaryEdit,
  val leftOver: MoneyFigure,
  val savings: Long,
  val broughtForward: Long,
  val savingsNow: Long,
  val groups: List<GroupUi>,
  val places: List<Place>,
  val newGroupName: String,
  val editor: Editor,
)

sealed interface BudgetScreenState {
  data object Loading : BudgetScreenState
  data object Missing : BudgetScreenState
  data class Ready(val ui: BudgetUi) : BudgetScreenState
}

sealed interface BudgetEffect {
  data class Message(val message: Int) : BudgetEffect
}

fun Budget.toUi(
  allocation: Allocation,
  places: List<Place>,
  salaryEdit: SalaryEdit,
  newGroupName: String,
  editor: Editor,
): BudgetUi {
  val byId = allocation.groups.associateBy { it.groupId }
  return BudgetUi(
    budgetId = id,
    title = title,
    periodLabel = period.label(),
    releasedOn = releasedOn,
    salary = salary,
    salaryEdit = salaryEdit,
    leftOver = allocation.leftOver.toMoney(),
    savings = allocation.savings,
    broughtForward = broughtForward,
    savingsNow = savingsNow(broughtForward, allocation.savings),
    groups = groups.map { group ->
      val math = byId.getValue(group.id)
      GroupUi(
        id = group.id,
        name = group.name,
        newLineIsSetAside = group.newLineIsSetAside,
        figure = MoneyFigure(math.amount, math.percent, math.alert),
        lines = group.lines.map { line ->
          LineUi(
            id = line.id,
            groupId = group.id,
            name = line.name,
            direction = line.direction,
            fundedBy = line.fundedBy,
            placeId = line.placeId,
            placeName = line.placeName,
            amount = line.amount,
          )
        },
      )
    },
    places = places,
    newGroupName = newGroupName,
    editor = editor,
  )
}

private fun Figure.toMoney() = MoneyFigure(amount, percent, alert)
