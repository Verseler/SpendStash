package com.verseler.spendstash.presentation.list

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.verseler.spendstash.R
import com.verseler.spendstash.domain.Budget
import com.verseler.spendstash.domain.BudgetRepository
import com.verseler.spendstash.domain.Place
import com.verseler.spendstash.domain.PocketTotal
import com.verseler.spendstash.domain.allocate
import com.verseler.spendstash.domain.dragShiftPx
import com.verseler.spendstash.domain.label
import com.verseler.spendstash.domain.movedIds
import com.verseler.spendstash.domain.reorderTarget
import com.verseler.spendstash.domain.nextPocketColor
import com.verseler.spendstash.domain.pocketTotals
import com.verseler.spendstash.domain.savingsNow
import com.verseler.spendstash.presentation.budget.BudgetEffect
import com.verseler.spendstash.presentation.budget.BudgetEvent
import com.verseler.spendstash.presentation.budget.Editor
import com.verseler.spendstash.presentation.budget.MoneyFigure
import com.verseler.spendstash.presentation.budget.PocketsSheet
import com.verseler.spendstash.presentation.budget.PlaceRename
import com.verseler.spendstash.presentation.common.SalarySplitBar
import com.verseler.spendstash.presentation.common.pesoOrDash
import com.verseler.spendstash.presentation.common.splitWeights
import com.verseler.spendstash.presentation.spendStashRepository
import com.verseler.spendstash.presentation.theme.ButtonShape
import com.verseler.spendstash.presentation.theme.CardShape
import com.verseler.spendstash.presentation.theme.OverDark
import com.verseler.spendstash.presentation.theme.pocketDye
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate

@Immutable
data class BudgetListItem(
  val id: String,
  val title: String,
  val periodLabel: String,
  val leftOver: MoneyFigure,
  val savingsNow: Long,
  val splitWeights: List<Float>,
  val over: Boolean,
)

sealed interface BudgetListState {
  data object Loading : BudgetListState
  data class Ready(
    val items: List<BudgetListItem>,
    val pockets: List<PocketTotal>,
    val places: List<Place>,
    val editor: Editor,
  ) : BudgetListState
}

class BudgetListViewModel(private val repository: BudgetRepository) : ViewModel() {
  private val editor = MutableStateFlow<Editor>(Editor.None)
  private var latestPlaces: List<Place> = emptyList()
  private val _effects = Channel<BudgetEffect>(Channel.BUFFERED)
  val effects: Flow<BudgetEffect> = _effects.receiveAsFlow()

  val state: StateFlow<BudgetListState> = combine(
    repository.observeBudgets(),
    repository.observePlaces(),
    editor,
  ) { budgets, places, current ->
    latestPlaces = places
    BudgetListState.Ready(
      items = budgets.map { it.toItem() },
      pockets = pocketTotals(budgets, places, LocalDate.now()),
      places = places,
      editor = current,
    )
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetListState.Loading)

  fun reorderBudgets(ids: List<String>) {
    launchWrite { repository.reorderBudgets(ids) }
  }

  fun reorderPlaces(ids: List<String>) {
    launchWrite { repository.reorderPlaces(ids) }
  }

  fun onEvent(event: BudgetEvent) {
    when (event) {
      BudgetEvent.DismissEditor -> editor.update { Editor.None }
      BudgetEvent.OpenPockets -> editor.update { Editor.Pockets() }
      BudgetEvent.StartAddPlace -> editor.update { current ->
        if (current is Editor.Pockets) current.copy(adding = true, newColor = nextPocketColor(latestPlaces.map { it.color })) else current
      }
      is BudgetEvent.NewPlaceText -> editor.update { current ->
        if (current is Editor.Pockets) current.copy(newName = event.text) else current
      }
      is BudgetEvent.NewPlaceColor -> editor.update { current ->
        if (current is Editor.Pockets) current.copy(newColor = event.color) else current
      }
      BudgetEvent.SaveNewPlace -> saveNewPlace()
      is BudgetEvent.StartRenamePlace -> startRenamePlace(event.placeId)
      is BudgetEvent.PlaceNameText -> editor.update { current ->
        if (current is Editor.Pockets && current.renaming != null) {
          current.copy(renaming = current.renaming.copy(text = event.text, error = false))
        } else {
          current
        }
      }
      is BudgetEvent.PlaceColor -> editor.update { current ->
        if (current is Editor.Pockets && current.renaming != null) {
          current.copy(renaming = current.renaming.copy(color = event.color))
        } else {
          current
        }
      }
      BudgetEvent.SavePlaceName -> savePlaceName()
      BudgetEvent.CancelPlaceRename -> editor.update { current ->
        if (current is Editor.Pockets) current.copy(renaming = null) else current
      }
      is BudgetEvent.DeletePlace -> deletePlace(event.placeId)
      else -> Unit
    }
  }

  private fun saveNewPlace() {
    val current = editor.value as? Editor.Pockets ?: return
    launchWrite {
      if (repository.addPlace(current.newName, current.newColor) != null) {
        editor.update { pockets ->
          if (pockets is Editor.Pockets) pockets.copy(adding = false, newName = "") else pockets
        }
      }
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
      if (!repository.deletePlace(placeId)) _effects.send(BudgetEffect.Message(R.string.error_place_used))
    }
  }

  private fun launchWrite(block: suspend () -> Unit) {
    viewModelScope.launch {
      runCatching { block() }.onFailure { _effects.send(BudgetEffect.Message(R.string.error_save)) }
    }
  }
}

private fun Budget.toItem(): BudgetListItem {
  val allocation = allocate(this)
  val left = allocation.leftOver
  return BudgetListItem(
    id = id,
    title = title,
    periodLabel = period.label(),
    leftOver = MoneyFigure(left.amount, left.percent, left.alert),
    savingsNow = savingsNow(broughtForward, allocation.savings),
    splitWeights = splitWeights(allocation),
    over = left.alert,
  )
}

@Composable
fun BudgetListRoute(onCreate: () -> Unit, onOpen: (String) -> Unit) {
  val repository = spendStashRepository()
  val viewModel = viewModel { BudgetListViewModel(repository) }
  val state by viewModel.state.collectAsStateWithLifecycle()
  val onEvent = remember(viewModel) { { event: BudgetEvent -> viewModel.onEvent(event) } }
  val snackbar = remember { SnackbarHostState() }
  val context = LocalContext.current
  LaunchedEffect(viewModel) {
    viewModel.effects.collect { effect ->
      when (effect) {
        is BudgetEffect.Message -> snackbar.showSnackbar(context.getString(effect.message))
      }
    }
  }
  BudgetListScreen(
    state = state,
    snackbarHostState = snackbar,
    onCreate = onCreate,
    onOpen = onOpen,
    onReorderBudgets = viewModel::reorderBudgets,
    onReorderPlaces = viewModel::reorderPlaces,
    onEvent = onEvent,
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetListScreen(
  state: BudgetListState,
  snackbarHostState: SnackbarHostState,
  onCreate: () -> Unit,
  onOpen: (String) -> Unit,
  onReorderBudgets: (List<String>) -> Unit,
  onReorderPlaces: (List<String>) -> Unit,
  onEvent: (BudgetEvent) -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        title = { Text(stringResource(R.string.app_name)) },
        actions = {
          TextButton(
            onClick = { onEvent(BudgetEvent.OpenPockets) },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
          ) { Text(stringResource(R.string.pockets)) }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    bottomBar = {
      Button(onClick = onCreate, modifier = Modifier.fillMaxWidth().padding(16.dp), shape = ButtonShape) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.new_budget))
      }
    },
  ) { padding ->
    when (state) {
      BudgetListState.Loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
      is BudgetListState.Ready -> {
        BudgetList(state.items, state.pockets, onOpen, onReorderBudgets, onReorderPlaces, Modifier.padding(padding))
        val editor = state.editor
        if (editor is Editor.Pockets) PocketsSheet(editor = editor, places = state.places, onEvent = onEvent)
      }
    }
  }
}

@Composable
private fun BudgetList(
  items: List<BudgetListItem>,
  pockets: List<PocketTotal>,
  onOpen: (String) -> Unit,
  onReorderBudgets: (List<String>) -> Unit,
  onReorderPlaces: (List<String>) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxSize()) {
    if (pockets.isNotEmpty()) {
      PocketRow(pockets, onReorderPlaces)
    }
    BudgetCards(items, onOpen, onReorderBudgets, Modifier.weight(1f))
  }
}

@Composable
private fun PocketRow(pockets: List<PocketTotal>, onReorder: (List<String>) -> Unit) {
  val hold = remember { mutableStateOf<Hold?>(null) }
  val spans = remember { mutableStateMapOf<String, Float>() }
  val gapPx = with(LocalDensity.current) { 8.dp.toPx() }
  val ids = pockets.map { it.id }
  LazyRow(
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    itemsIndexed(items = pockets, key = { _, pocket -> pocket.id }, contentType = { _, _ -> "pocket" }) { index, pocket ->
      PocketCard(pocket, index, pockets.size, ids, hold, spans, gapPx, onReorder)
    }
  }
}

@Composable
private fun PocketCard(
  pocket: PocketTotal,
  index: Int,
  count: Int,
  ids: List<String>,
  hold: MutableState<Hold?>,
  spans: SnapshotStateMap<String, Float>,
  gapPx: Float,
  onReorder: (List<String>) -> Unit,
) {
  val dye = pocketDye(pocket.color)
  val amount = pesoOrDash(pocket.amount)
  val description = stringResource(R.string.cd_pocket, pocket.name, amount)
  val moveUp = stringResource(R.string.move_up, pocket.name)
  val moveDown = stringResource(R.string.move_down, pocket.name)
  val shift = dragShift(index, count, hold.value, spans, gapPx)
  val held = hold.value?.id == pocket.id
  Column(
    modifier = Modifier
      .zIndex(if (held) 1f else 0f)
      .graphicsLayer {
        translationX = shift
        scaleX = if (held) 1.03f else 1f
        scaleY = if (held) 1.03f else 1f
        shadowElevation = if (held) 10f else 0f
        shape = CardShape
        clip = false
      }
      .width(156.dp)
      .holdToReorder(pocket.id, index, count, horizontal = true, hold, ids, spans, gapPx, onReorder, onTap = null)
      .clip(CardShape)
      .background(dye.ground)
      .clearAndSetSemantics {
        contentDescription = description
        customActions = moveActions(index, count, ids, moveUp, moveDown, onReorder)
      }
      .padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(
      text = pocket.name,
      color = dye.mute,
      style = MaterialTheme.typography.titleSmall,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = amount,
      color = if (pocket.amount < 0) OverDark else dye.ink,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.SemiBold,
      softWrap = false,
    )
  }
}

@Composable
private fun BudgetCards(
  items: List<BudgetListItem>,
  onOpen: (String) -> Unit,
  onReorder: (List<String>) -> Unit,
  modifier: Modifier = Modifier,
) {
  val hold = remember { mutableStateOf<Hold?>(null) }
  val spans = remember { mutableStateMapOf<String, Float>() }
  val gapPx = with(LocalDensity.current) { 10.dp.toPx() }
  val ids = items.map { it.id }
  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (items.isEmpty()) {
      item(key = "empty", contentType = "empty") {
        Column(
          modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            Icons.Filled.AccountBalanceWallet,
            contentDescription = null,
            modifier = Modifier.size(36.dp),
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = stringResource(R.string.empty_budgets),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
    itemsIndexed(items = items, key = { _, item -> item.id }, contentType = { _, _ -> "budget" }) { index, item ->
      BudgetCard(item, index, items.size, ids, hold, spans, gapPx, { onOpen(item.id) }, onReorder)
    }
  }
}

@Composable
private fun BudgetCard(
  item: BudgetListItem,
  index: Int,
  count: Int,
  ids: List<String>,
  hold: MutableState<Hold?>,
  spans: SnapshotStateMap<String, Float>,
  gapPx: Float,
  onOpen: () -> Unit,
  onReorder: (List<String>) -> Unit,
) {
  val amount = pesoOrDash(item.leftOver.amount)
  val description = stringResource(R.string.cd_budget_card, item.title, item.periodLabel, amount, pesoOrDash(item.savingsNow))
  val moveUp = stringResource(R.string.move_up, item.title)
  val moveDown = stringResource(R.string.move_down, item.title)
  val amountColor = when {
    item.leftOver.alert -> MaterialTheme.colorScheme.error
    item.leftOver.amount != null -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
  }
  val shift = dragShift(index, count, hold.value, spans, gapPx)
  val held = hold.value?.id == item.id
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .zIndex(if (held) 1f else 0f)
      .graphicsLayer {
        translationY = shift
        scaleX = if (held) 1.02f else 1f
        scaleY = if (held) 1.02f else 1f
        shadowElevation = if (held) 8f else 0f
        shape = CardShape
        clip = false
      }
      .holdToReorder(item.id, index, count, horizontal = false, hold, ids, spans, gapPx, onReorder, onOpen)
      .clip(CardShape)
      .background(MaterialTheme.colorScheme.surfaceContainerLow)
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CardShape)
      .clearAndSetSemantics {
        role = Role.Button
        contentDescription = description
        onClick { onOpen(); true }
        customActions = moveActions(index, count, ids, moveUp, moveDown, onReorder)
      }
      .padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(modifier = Modifier.weight(1f)) {
        Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(item.periodLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = amount,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = if (item.leftOver.amount != null) FontWeight.SemiBold else FontWeight.Normal,
          color = amountColor,
          softWrap = false,
        )
        Text(stringResource(R.string.left_over), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
    if (item.splitWeights.isNotEmpty()) {
      SalarySplitBar(weights = item.splitWeights, over = item.over)
    }
    Text(
      text = stringResource(R.string.savings_now_amount, pesoOrDash(item.savingsNow)),
      style = MaterialTheme.typography.bodySmall,
      color = if (item.savingsNow < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

private data class Hold(val id: String, val from: Int, val offset: Float)

private fun dragShift(
  index: Int,
  count: Int,
  hold: Hold?,
  spans: SnapshotStateMap<String, Float>,
  gapPx: Float,
): Float {
  if (hold == null) return 0f
  // shortcut: one card plus the gap is a slot, upgrade if card heights differ enough to skip a neighbor
  val span = (spans[hold.id] ?: 0f) + gapPx
  val target = reorderTarget(hold.from, hold.offset, span, count)
  return dragShiftPx(index, hold.from, target, span, hold.offset)
}

private fun moveActions(
  index: Int,
  count: Int,
  ids: List<String>,
  moveUp: String,
  moveDown: String,
  onReorder: (List<String>) -> Unit,
): List<CustomAccessibilityAction> = buildList {
  if (index > 0) add(CustomAccessibilityAction(moveUp) { onReorder(movedIds(ids, index, index - 1)); true })
  if (index < count - 1) add(CustomAccessibilityAction(moveDown) { onReorder(movedIds(ids, index, index + 1)); true })
}

@Composable
private fun Modifier.holdToReorder(
  id: String,
  index: Int,
  count: Int,
  horizontal: Boolean,
  hold: MutableState<Hold?>,
  ids: List<String>,
  spans: SnapshotStateMap<String, Float>,
  gapPx: Float,
  onReorder: (List<String>) -> Unit,
  onTap: (() -> Unit)?,
): Modifier {
  val haptic = LocalHapticFeedback.current
  val drag = this
    .onSizeChanged { spans[id] = (if (horizontal) it.width else it.height).toFloat() }
    .pointerInput(id, index, count, ids, horizontal) {
      detectDragGesturesAfterLongPress(
        onDragStart = {
          if (count >= 2) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            hold.value = Hold(id, index, 0f)
          }
        },
        onDrag = { change, amount ->
          val current = hold.value?.takeIf { it.id == id }
          if (current != null) {
            change.consume()
            val delta = if (horizontal) amount.x else amount.y
            hold.value = current.copy(offset = current.offset + delta)
          }
        },
        onDragEnd = {
          val current = hold.value?.takeIf { it.id == id }
          hold.value = null
          if (current != null) {
            val span = (spans[id] ?: 0f) + gapPx
            val target = reorderTarget(current.from, current.offset, span, count)
            if (target != current.from) onReorder(movedIds(ids, current.from, target))
          }
        },
        onDragCancel = { if (hold.value?.id == id) hold.value = null },
      )
    }
  return if (onTap == null) drag else drag.pointerInput(id) { detectTapGestures(onTap = { onTap() }) }
}
