package app.velor.feature.transactions.presentation.ui.ledger

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.button.enums.IconButtonStyle
import app.velor.core.designsystem.component.card.AmountPair
import app.velor.core.designsystem.component.chip.Chip
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.header.MonthSwitcher
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.ledger.DayHeader
import app.velor.core.designsystem.component.ledger.LedgerEntryRow
import app.velor.core.designsystem.component.ledger.TodayDivider
import app.velor.core.designsystem.component.ledger.TodayPill
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.skeleton.LedgerRowSkeleton
import app.velor.core.designsystem.component.skeleton.Skeleton
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.textfield.SearchField
import app.velor.core.designsystem.component.textfield.rememberSyncedTextFieldState
import app.velor.core.designsystem.resources.ic_search
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.dayLabel
import app.velor.core.designsystem.util.dayMonthLabel
import app.velor.core.designsystem.util.monthYearLabel
import app.velor.core.designsystem.util.todayLabel
import app.velor.core.domain.finance.rule.StatementFilter
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navstack.LocalTabReselections
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.EmptyReason
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerIntent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerIntentReceiver
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerListItem
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerStatus
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerUiEvent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerUiState
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.ScrollTarget
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.ledger_all_months
import app.velor.feature.transactions.resources.ledger_balance
import app.velor.feature.transactions.resources.ledger_balance_short
import app.velor.feature.transactions.resources.ledger_empty_expense
import app.velor.feature.transactions.resources.ledger_empty_income
import app.velor.feature.transactions.resources.ledger_empty_month
import app.velor.feature.transactions.resources.ledger_empty_resolved
import app.velor.feature.transactions.resources.ledger_empty_search
import app.velor.feature.transactions.resources.ledger_empty_today
import app.velor.feature.transactions.resources.ledger_error_text
import app.velor.feature.transactions.resources.ledger_error_title
import app.velor.feature.transactions.resources.ledger_filter_all
import app.velor.feature.transactions.resources.ledger_filter_expense
import app.velor.feature.transactions.resources.ledger_filter_income
import app.velor.feature.transactions.resources.ledger_filter_to_resolve
import app.velor.feature.transactions.resources.ledger_forecast
import app.velor.feature.transactions.resources.ledger_result
import app.velor.feature.transactions.resources.ledger_search
import app.velor.feature.transactions.resources.ledger_search_close
import app.velor.feature.transactions.resources.ledger_search_hint
import app.velor.feature.transactions.resources.ledger_title
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.ui.resources.Res as UiRes
import app.velor.core.ui.resources.try_again

private val contentMaxWidth = VelorTheme.sizing.maxWidthContent
private const val SKELETON_ROWS = 6
private const val LEADING_ITEMS = 1

@Composable
internal fun LedgerScreen(
    uiState: LedgerUiState,
    uiEvent: Flow<LedgerUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<LedgerIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    onBack: (() -> Unit)? = null,
) {
    UiEventsObserver(uiEvent) { event ->
        when (event) {
            is LedgerUiEvent.NavigateTo -> onNavigate(event.navigationModel)
        }
    }
    val reselections = LocalTabReselections.current
    val latestIntent by rememberUpdatedState(onExecuteIntent)
    LaunchedEffect(reselections) {
        reselections.events.collect { if (it == RootTabSlot.LEDGER) latestIntent(LedgerIntent.ReturnToToday) }
    }
    val listState = rememberLazyListState()
    val searchLabel = stringResource(
        if (uiState.searching) Res.string.ledger_search_close else Res.string.ledger_search,
    )
    ContentContainer(modifier = Modifier.fillMaxSize(), maxWidth = contentMaxWidth) {
        ScreenHeader(
            title = stringResource(Res.string.ledger_title),
            onBack = onBack,
            actions = {
                IconButton(
                    style = if (uiState.searching) IconButtonStyle.Filled else IconButtonStyle.Outlined,
                    onClick = { onExecuteIntent(LedgerIntent.ToggleSearch) },
                ) {
                    Icon(
                        modifier = Modifier.size(VelorTheme.sizing.iconMd),
                        painter = painterResource(DesignSystemRes.drawable.ic_search),
                        contentDescription = searchLabel,
                    )
                }
            },
        )
        if (uiState.searching) {
            val queryState = rememberSyncedTextFieldState(uiState.query) { onExecuteIntent(LedgerIntent.SetQuery(it)) }
            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
            SearchField(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = VelorTheme.spacing.xs)
                    .focusRequester(focusRequester),
                state = queryState,
                placeholderText = stringResource(Res.string.ledger_search_hint),
            )
        }
        when (uiState.status) {
            LedgerStatus.Loading -> Skeleton(
                modifier = Modifier.padding(top = VelorTheme.spacing.md),
                loading = true,
                placeholder = { Column { repeat(SKELETON_ROWS) { LedgerRowSkeleton(index = it) } } },
                content = {},
            )
            LedgerStatus.Error -> EmptyState(
                title = stringResource(Res.string.ledger_error_title),
                text = stringResource(Res.string.ledger_error_text),
                action = {
                    Button(
                        text = stringResource(UiRes.string.try_again),
                        onClick = { onExecuteIntent(LedgerIntent.Retry) },
                    )
                },
            )
            LedgerStatus.Ready -> LedgerList(
                uiState = uiState,
                listState = listState,
                onExecuteIntent = onExecuteIntent,
            )
        }
    }
}

@Composable
private fun LedgerList(
    uiState: LedgerUiState,
    listState: LazyListState,
    onExecuteIntent: (Intent<LedgerIntentReceiver>) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val items by rememberUpdatedState(uiState.items)
    val request = uiState.scroll
    LaunchedEffect(request.id) {
        if (request.id > uiState.scrollHandled) {
            val index = scrollIndexOf(items, request.target)
            listState.scrollToItem(if (index < 0) 0 else index + LEADING_ITEMS)
            onExecuteIntent(LedgerIntent.ScrollHandled(request.id))
        }
    }
    val todayIndex = remember(uiState.items) {
        uiState.items.indexOfFirst { it is LedgerListItem.DayHeader && it.today }
            .takeIf { it >= 0 }?.plus(LEADING_ITEMS)
    }
    val todayAbove by remember(todayIndex) {
        derivedStateOf {
            val target = todayIndex
            when {
                target == null -> null
                listState.firstVisibleItemIndex > target -> true
                (listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) < target -> false
                else -> null
            }
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(modifier = Modifier.fillMaxSize(), state = listState) {
            item(key = "summary", contentType = "summary") {
                Summary(uiState = uiState, onExecuteIntent = onExecuteIntent)
            }
            items(items = uiState.items, key = { it.key }, contentType = { it::class }) { item ->
                ListItem(
                    item = item,
                    balanceCents = uiState.balanceCents,
                    monthWide = uiState.monthWide,
                    currentYear = uiState.today?.year,
                    onExecuteIntent = onExecuteIntent,
                )
            }
        }
        todayAbove?.let { above ->
            TodayPill(
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = VelorTheme.spacing.md),
                above = above,
                onClick = { scope.launch { todayIndex?.let { listState.animateScrollToItem(it) } } },
            )
        }
    }
}

private fun scrollIndexOf(items: List<LedgerListItem>, target: ScrollTarget): Int = when (target) {
    ScrollTarget.Top -> -1
    ScrollTarget.Today -> items.indexOfFirst { it is LedgerListItem.DayHeader && it.today }
    is ScrollTarget.Day -> {
        val headers = items.withIndex().filter { it.value is LedgerListItem.DayHeader }
        val hit = headers.firstOrNull { (it.value as LedgerListItem.DayHeader).date <= target.date }
            ?: headers.lastOrNull()
        hit?.index ?: -1
    }
}

@Composable
private fun Summary(uiState: LedgerUiState, onExecuteIntent: (Intent<LedgerIntentReceiver>) -> Unit) {
    Column(
        modifier = Modifier.padding(top = VelorTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        if (uiState.monthWide) {
            MonthSwitcher(
                label = monthYearLabel(uiState.month),
                onPrevious = { onExecuteIntent(LedgerIntent.PreviousMonth) },
                onNext = { onExecuteIntent(LedgerIntent.NextMonth) },
            )
        }
        AmountPair(
            startLabel = stringResource(Res.string.ledger_balance),
            startCents = uiState.balanceCents,
            endLabel = stringResource(Res.string.ledger_result),
            endCents = uiState.resultCents,
            endNote = if (uiState.hasForecast) {
                {
                    Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                        Text(
                            text = stringResource(Res.string.ledger_forecast),
                            variant = TextVariant.Caption,
                            maxLines = 1,
                        )
                        MoneyText(
                            cents = uiState.forecastResultCents,
                            type = MoneyType.Muted,
                            variant = TextVariant.MonoCaption,
                        )
                    }
                }
            } else {
                null
            },
        )
        Filters(selected = uiState.filter, onSelect = { onExecuteIntent(LedgerIntent.SelectFilter(it)) })
        if (!uiState.monthWide) {
            Text(
                text = stringResource(Res.string.ledger_all_months),
                variant = TextVariant.Caption,
                color = VelorTheme.colors.muted,
            )
        }
    }
}

@Composable
private fun Filters(selected: StatementFilter, onSelect: (StatementFilter) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        StatementFilter.entries.forEach { filter ->
            Chip(
                text = stringResource(
                    when (filter) {
                        StatementFilter.ALL -> Res.string.ledger_filter_all
                        StatementFilter.TO_RESOLVE -> Res.string.ledger_filter_to_resolve
                        StatementFilter.INCOME -> Res.string.ledger_filter_income
                        StatementFilter.EXPENSE -> Res.string.ledger_filter_expense
                    },
                ),
                selected = filter == selected,
                onClick = { onSelect(filter) },
            )
        }
    }
}

@Composable
private fun ListItem(
    item: LedgerListItem,
    balanceCents: Long,
    monthWide: Boolean,
    currentYear: Int?,
    onExecuteIntent: (Intent<LedgerIntentReceiver>) -> Unit,
) {
    when (item) {
        is LedgerListItem.DayHeader -> if (item.today) {
            TodayDivider(label = todayLabel(item.date)) {
                Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                    Text(
                        text = stringResource(Res.string.ledger_balance_short),
                        variant = TextVariant.MonoCaption,
                        color = VelorTheme.colors.muted,
                    )
                    MoneyText(cents = balanceCents, type = MoneyType.Muted, variant = TextVariant.MonoCaption)
                }
            }
        } else {
            val label = if (monthWide) dayLabel(item.date) else dayMonthLabel(item.date, currentYear ?: item.date.year)
            DayHeader(label = label, totalCents = item.totalCents)
        }
        is LedgerListItem.Entry -> LedgerEntryRow(
            entry = item.entry,
            onPay = { onExecuteIntent(LedgerIntent.PayEntry(item.entry.id)) },
            onClick = { onExecuteIntent(LedgerIntent.OpenEntry(item.entry.id)) },
        )
        LedgerListItem.EmptyToday -> EmptyLine(stringResource(Res.string.ledger_empty_today))
        is LedgerListItem.Empty -> EmptyLine(
            stringResource(
                when (item.reason) {
                    EmptyReason.Month -> Res.string.ledger_empty_month
                    EmptyReason.NoResults -> Res.string.ledger_empty_search
                    EmptyReason.AllResolved -> Res.string.ledger_empty_resolved
                    EmptyReason.NoIncome -> Res.string.ledger_empty_income
                    EmptyReason.NoExpense -> Res.string.ledger_empty_expense
                },
            ),
        )
    }
}

@Composable
private fun EmptyLine(text: String) {
    Text(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = VelorTheme.spacing.md, horizontal = VelorTheme.spacing.xxs),
        text = text,
        variant = TextVariant.BodySmall,
        color = VelorTheme.colors.muted,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    val today = LocalDate(2026, 12, 18)
    VelorTheme {
        LedgerScreen(
            uiState = LedgerUiState(
                status = LedgerStatus.Ready,
                month = YearMonth(2026, 12),
                balanceCents = 1245030,
                resultCents = 320000,
                forecastResultCents = 280000,
                today = today,
                items = listOf(
                    LedgerListItem.DayHeader(today, today = true, totalCents = null),
                    LedgerListItem.EmptyToday,
                ),
            ),
        )
    }
}
