package com.verseler.spendstash.presentation.budget

import androidx.compose.runtime.Immutable
import com.verseler.spendstash.domain.Allocation
import com.verseler.spendstash.domain.Budget
import com.verseler.spendstash.domain.Direction
import com.verseler.spendstash.domain.Figure
import com.verseler.spendstash.domain.FundedBy
import com.verseler.spendstash.domain.Place
import com.verseler.spendstash.domain.label
import com.verseler.spendstash.domain.savingsNow
import java.time.LocalDate

enum class SalaryTarget { EXPECTED, ACTUAL }

@Immutable
data class SalaryEdit(val field: SalaryTarget? = null, val text: String = "")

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
  val expected: Long,
  val actual: Long?,
)

@Immutable
data class GroupUi(
  val id: String,
  val name: String,
  val newLineIsSetAside: Boolean,
  val expected: MoneyFigure,
  val actual: MoneyFigure,
  val lines: List<LineUi>,
)

@Immutable
data class LineDraft(
  val id: String?,
  val groupId: String,
  val name: String,
  val expectedText: String,
  val actualText: String,
  val direction: Direction,
  val fundedBy: FundedBy,
  val placeId: String,
  val addingPlace: Boolean = false,
  val newPlaceName: String = "",
  val nameError: Boolean = false,
  val expectedError: Boolean = false,
  val actualError: Boolean = false,
  val placeError: Boolean = false,
)

@Immutable
data class PlaceRename(val id: String, val text: String, val error: Boolean = false)

@Immutable
sealed interface Editor {
  data object None : Editor
  data class Line(val draft: LineDraft) : Editor
  data class Pockets(
    val renaming: PlaceRename? = null,
    val adding: Boolean = false,
    val newName: String = "",
  ) : Editor
  data class RenameBudget(val text: String, val error: Boolean = false) : Editor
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
  val expectedSalary: Long,
  val actualSalary: Long?,
  val salaryEdit: SalaryEdit,
  val expectedLeftOver: MoneyFigure,
  val actualLeftOver: MoneyFigure,
  val expectedSavings: Long,
  val actualSavings: Long,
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
    expectedSalary = expectedSalary,
    actualSalary = actualSalary,
    salaryEdit = salaryEdit,
    expectedLeftOver = allocation.expectedLeftOver.toMoney(),
    actualLeftOver = allocation.actualLeftOver.toMoney(),
    expectedSavings = allocation.expectedSavings,
    actualSavings = allocation.actualSavings,
    broughtForward = broughtForward,
    savingsNow = savingsNow(broughtForward, allocation.actualSavings),
    groups = groups.map { group ->
      val math = byId.getValue(group.id)
      GroupUi(
        id = group.id,
        name = group.name,
        newLineIsSetAside = group.newLineIsSetAside,
        expected = MoneyFigure(math.expectedAmount, math.expectedPercent, math.expectedAlert),
        actual = MoneyFigure(math.actualAmount, math.actualPercent, math.actualAlert),
        lines = group.lines.map { line ->
          LineUi(
            id = line.id,
            groupId = group.id,
            name = line.name,
            direction = line.direction,
            fundedBy = line.fundedBy,
            placeId = line.placeId,
            placeName = line.placeName,
            expected = line.expected,
            actual = line.actual,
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
