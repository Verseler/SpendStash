package com.verseler.spendstash.presentation.list

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
import com.verseler.spendstash.domain.label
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

  fun moveBudget(id: String, up: Boolean) {
    launchWrite { repository.moveBudget(id, up) }
  }

  fun onEvent(event: BudgetEvent) {
    when (event) {
      BudgetEvent.DismissEditor -> editor.update { Editor.None }
      BudgetEvent.OpenPockets -> editor.update { Editor.Pockets() }
      BudgetEvent.StartAddPlace -> editor.update { current ->
        if (current is Editor.Pockets) current.copy(adding = true) else current
      }
      is BudgetEvent.NewPlaceText -> editor.update { current ->
        if (current is Editor.Pockets) current.copy(newName = event.text) else current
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
      BudgetEvent.SavePlaceName -> savePlaceName()
      BudgetEvent.CancelPlaceRename -> editor.update { current ->
        if (current is Editor.Pockets) current.copy(renaming = null) else current
      }
      is BudgetEvent.DeletePlace -> deletePlace(event.placeId)
      is BudgetEvent.MovePlace -> launchWrite { repository.movePlace(event.placeId, event.up) }
      else -> Unit
    }
  }

  private fun saveNewPlace() {
    val current = editor.value as? Editor.Pockets ?: return
    launchWrite {
      if (repository.addPlace(current.newName) != null) {
        editor.update { pockets ->
          if (pockets is Editor.Pockets) pockets.copy(adding = false, newName = "") else pockets
        }
      }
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
    onMove = viewModel::moveBudget,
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
  onMove: (String, Boolean) -> Unit,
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
        BudgetList(state.items, state.pockets, onOpen, onMove, Modifier.padding(padding))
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
  onMove: (String, Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxSize()) {
    if (pockets.isNotEmpty()) {
      LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(items = pockets, key = { it.id }, contentType = { "pocket" }) { pocket ->
          PocketCard(pocket)
        }
      }
    }
    BudgetCards(items, onOpen, onMove, Modifier.weight(1f))
  }
}

@Composable
private fun PocketCard(pocket: PocketTotal) {
  val amount = pesoOrDash(pocket.amount)
  Column(
    modifier = Modifier
      .width(156.dp)
      .clip(CardShape)
      .background(MaterialTheme.colorScheme.surfaceContainerLow)
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CardShape)
      .padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(
      text = pocket.name,
      style = MaterialTheme.typography.titleSmall,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = amount,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.SemiBold,
      color = if (pocket.amount < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
      softWrap = false,
    )
  }
}

@Composable
private fun BudgetCards(
  items: List<BudgetListItem>,
  onOpen: (String) -> Unit,
  onMove: (String, Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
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
      BudgetCard(
        item = item,
        showMove = items.size > 1,
        canMoveUp = index > 0,
        canMoveDown = index < items.lastIndex,
        onOpen = { onOpen(item.id) },
        onMoveUp = { onMove(item.id, true) },
        onMoveDown = { onMove(item.id, false) },
      )
    }
  }
}

@Composable
private fun BudgetCard(
  item: BudgetListItem,
  showMove: Boolean,
  canMoveUp: Boolean,
  canMoveDown: Boolean,
  onOpen: () -> Unit,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
) {
  val amount = pesoOrDash(item.leftOver.amount)
  val description = stringResource(R.string.cd_budget_card, item.title, item.periodLabel, amount, pesoOrDash(item.savingsNow))
  val amountColor = when {
    item.leftOver.alert -> MaterialTheme.colorScheme.error
    item.leftOver.amount != null -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
  }
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(CardShape)
      .background(MaterialTheme.colorScheme.surfaceContainerLow)
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CardShape),
    verticalAlignment = Alignment.CenterVertically,
  ) {
  Column(
    modifier = Modifier
      .weight(1f)
      .clickable(role = Role.Button, onClick = onOpen)
      .clearAndSetSemantics { contentDescription = description }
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
    if (showMove) {
      Column {
        IconButton(onClick = onMoveUp, enabled = canMoveUp) {
          Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.move_up, item.title))
        }
        IconButton(onClick = onMoveDown, enabled = canMoveDown) {
          Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.move_down, item.title))
        }
      }
    }
  }
}
