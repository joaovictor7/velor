package app.velor.feature.transactions.presentation.ui.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.empty.ErrorState
import app.velor.core.designsystem.component.header.MonthPickerSheet
import app.velor.core.designsystem.composition.BackInterceptor
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.card.AmountPair
import app.velor.core.designsystem.component.chip.Chip
import app.velor.core.designsystem.component.currency.CurrencyScopeNote
import app.velor.core.designsystem.component.header.MonthSwitcher
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.list.CollapsibleSection
import app.velor.core.designsystem.component.ledger.DayHeader
import app.velor.core.designsystem.component.ledger.LedgerEntryRow
import app.velor.core.designsystem.component.ledger.LedgerEntryTableRow
import app.velor.core.designsystem.component.ledger.LedgerTable
import app.velor.core.designsystem.component.ledger.LedgerTableDayHeader
import app.velor.core.designsystem.component.ledger.OverduePaymentDialog
import app.velor.core.designsystem.component.ledger.TodayPill
import app.velor.core.designsystem.component.ledger.enums.LedgerTableLevel
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.scaffold.ListDetailLayout
import app.velor.core.designsystem.component.skeleton.AmountPairSkeleton
import app.velor.core.designsystem.component.skeleton.DayHeaderSkeleton
import app.velor.core.designsystem.component.skeleton.LedgerRowSkeleton
import app.velor.core.designsystem.component.skeleton.Skeleton
import app.velor.core.designsystem.component.skeleton.SkeletonBox
import app.velor.core.designsystem.component.swipe.SwipeBetween
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.textfield.SearchField
import app.velor.core.designsystem.component.textfield.rememberSyncedTextFieldState
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.extension.SideArrowShortcutsEffect
import app.velor.core.designsystem.extension.escapeGoesBack
import app.velor.core.designsystem.extension.rememberKeyboardOpen
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.designsystem.resources.ic_clock
import app.velor.core.designsystem.resources.ic_close
import app.velor.core.designsystem.resources.ic_flow_expense
import app.velor.core.designsystem.resources.ic_flow_income
import app.velor.core.designsystem.resources.ic_search
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.designsystem.util.fullMonthName
import app.velor.core.designsystem.util.monthInSentence
import app.velor.core.designsystem.util.monthYearLabel
import app.velor.core.designsystem.util.nextMonthName
import app.velor.core.designsystem.util.previousMonthName
import app.velor.core.designsystem.util.shortMonthLabel
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.domain.finance.rule.StatementFilter
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navstack.OnTabReselected
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.EmptyReason
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerContent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerIntent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerIntentReceiver
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerListItem
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerStatus
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerUiEvent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerUiState
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.ScrollRequest
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.ScrollTarget
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.SearchSummary
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.ledger_upcoming
import app.velor.feature.transactions.resources.ledger_until_end_of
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
import app.velor.feature.transactions.resources.ledger_expense
import app.velor.feature.transactions.resources.ledger_forecast
import app.velor.feature.transactions.resources.ledger_group_title
import app.velor.feature.transactions.resources.ledger_month_description
import app.velor.feature.transactions.resources.ledger_pick_month
import app.velor.feature.transactions.resources.ledger_result
import app.velor.feature.transactions.resources.ledger_search
import app.velor.feature.transactions.resources.ledger_search_close
import app.velor.feature.transactions.resources.ledger_search_count
import app.velor.feature.transactions.resources.ledger_search_hint
import app.velor.feature.transactions.resources.ledger_title
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val sectionSpacing = VelorTheme.spacing.lg
private val skeletonMonthWidth = 124.dp
private val skeletonDayRows = listOf(1, 2, 1, 2)
private val skeletonChipWidths = listOf(52.dp, 100.dp, 94.dp, 82.dp)
private val tableMinHeight = VelorTheme.sizing.maxHeightList
private const val LEADING_ITEMS = 1

@Composable
internal fun LedgerScreen(
    uiState: LedgerUiState,
    uiEvent: Flow<LedgerUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<LedgerIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    onBack: (() -> Unit)? = null,
    closesSearchOnBack: Boolean = false,
    onTop: Boolean = true,
    detail: @Composable (id: String, docked: Boolean) -> Unit = { _, _ -> },
) {
    val backClosesSearch = closesSearchOnBack && uiState.searching
    BackInterceptor(enabled = backClosesSearch) { onExecuteIntent(LedgerIntent.ToggleSearch) }
    val selectedId = uiState.selectedId
    BackInterceptor(enabled = onTop && selectedId != null) {
        selectedId?.let { onExecuteIntent(LedgerIntent.CloseEntry(it)) }
    }
    UiEventsObserver(uiEvent) { event ->
        when (event) {
            is LedgerUiEvent.NavigateTo -> onNavigate(event.navigationModel)
        }
    }
    OnTabReselected(RootTabSlot.LEDGER) { onExecuteIntent(LedgerIntent.ReturnToToday) }
    var pickingMonth by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val searchLabel = stringResource(
        if (uiState.searching) Res.string.ledger_search_close else Res.string.ledger_search,
    )
    val compact = LocalWindowWidthClass.current == WindowWidthClass.Compact
    val keyboardOpen = rememberKeyboardOpen()
    val focusManager = LocalFocusManager.current
    SideArrowShortcutsEffect(
        enabled = uiState.showsMonth,
        onPrevious = { onExecuteIntent(LedgerIntent.PreviousMonth) },
        onNext = { onExecuteIntent(LedgerIntent.NextMonth) },
    )
    ListDetailLayout(
        modifier = if (selectedId != null || backClosesSearch) {
            Modifier.escapeGoesBack(
                from = if (backClosesSearch) WindowWidthClass.Compact else WindowWidthClass.Medium,
            )
        } else {
            Modifier
        },
        detail = if (selectedId != null) {
            // Unless docked, it is a popup, which would stay over the screens opened on top of this one.
            { docked -> if (docked || onTop) detail(selectedId, docked) }
        } else {
            null
        },
    ) {
        ContentContainer(
            modifier = Modifier.fillMaxSize(),
            maxWidth = if (compact) VelorTheme.sizing.maxWidthContent else VelorTheme.sizing.maxWidthColumns,
            header = {
                ScreenHeader(
                    title = stringResource(Res.string.ledger_title),
                    onBack = onBack,
                    besideTitle = if (uiState.showsMonth) {
                        {
                            Month(
                                month = uiState.month,
                                onExecuteIntent = onExecuteIntent,
                                onPickMonth = { pickingMonth = true },
                                compact = compact,
                                currentYear = uiState.content?.today?.year,
                            )
                        }
                    } else if (uiState.status == LedgerStatus.Loading) {
                        {
                            SkeletonBox(
                                width = skeletonMonthWidth,
                                height = VelorTheme.sizing.controlSm,
                                shape = RoundedCornerShape(VelorTheme.radius.medium),
                            )
                        }
                    } else {
                        null
                    },
                    actions = {
                        IconButton(
                            onClick = { onExecuteIntent(LedgerIntent.ToggleSearch) },
                        ) {
                            Icon(
                                modifier = Modifier.size(VelorTheme.sizing.iconMd),
                                painter = painterResource(
                                    if (uiState.searching) {
                                        DesignSystemRes.drawable.ic_close
                                    } else {
                                        DesignSystemRes.drawable.ic_search
                                    },
                                ),
                                contentDescription = searchLabel,
                            )
                        }
                    },
                )
            },
        ) {
            if (uiState.searching) {
                val queryState = rememberSyncedTextFieldState(uiState.query) {
                    onExecuteIntent(LedgerIntent.SetQuery(it))
                }
                val focusRequester = remember { FocusRequester() }
                LaunchedEffect(Unit) { if (selectedId == null) focusRequester.requestFocus() }
                SearchField(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = VelorTheme.spacing.sm)
                        .focusRequester(focusRequester),
                    state = queryState,
                    placeholderText = stringResource(Res.string.ledger_search_hint),
                )
            }
            when (uiState.status) {
                LedgerStatus.Loading -> LedgerSkeleton()
                LedgerStatus.Error -> ErrorState(
                    title = stringResource(Res.string.ledger_error_title),
                    text = stringResource(Res.string.ledger_error_text),
                    onRetry = { onExecuteIntent(LedgerIntent.Retry) },
                )
                LedgerStatus.Ready -> {
                    Filters(
                        modifier = Modifier.padding(bottom = VelorTheme.spacing.sm),
                        selected = uiState.filter,
                        onSelect = { onExecuteIntent(LedgerIntent.SelectFilter(it)) },
                    )
                    uiState.content?.let { content ->
                        LedgerList(
                            content = content,
                            month = uiState.month,
                            filter = uiState.filter,
                            searching = uiState.searching,
                            showsMonth = uiState.showsMonth,
                            scrollHandled = uiState.scrollHandled,
                            selectedId = selectedId,
                            listState = listState,
                            onExecuteIntent = onExecuteIntent,
                            fullScreen = onBack != null,
                            onOpenEntry = {
                                if (!compact && keyboardOpen()) focusManager.clearFocus()
                                onExecuteIntent(
                                    if (compact) LedgerIntent.OpenEntry(it) else LedgerIntent.SelectEntry(it),
                                )
                            },
                        )
                    }
                }
            }
        }
    }
    val today = uiState.content?.today
    if (pickingMonth && uiState.status == LedgerStatus.Ready && today != null) {
        MonthPickerSheet(
            title = stringResource(Res.string.ledger_pick_month),
            selected = uiState.month,
            current = today.yearMonth,
            onSelect = { onExecuteIntent(LedgerIntent.SelectMonth(it)) },
            onDismiss = { pickingMonth = false },
        )
    }
    OverduePaymentDialog(
        entry = uiState.overduePayment,
        today = uiState.content?.today,
        onConfirm = { onExecuteIntent(LedgerIntent.ConfirmOverduePayment(it)) },
        onDismiss = { onExecuteIntent(LedgerIntent.DismissOverduePayment) },
    )
}

@Composable
private fun LedgerSkeleton() {
    Skeleton(
        loading = true,
        placeholder = {
            Column {
                Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                        skeletonChipWidths.forEach { width ->
                            SkeletonBox(width = width, height = VelorTheme.sizing.controlSm, shape = CircleShape)
                        }
                    }
                    AmountPairSkeleton()
                }
                Column(verticalArrangement = Arrangement.spacedBy(sectionSpacing)) {
                    skeletonDayRows.forEachIndexed { day, rows ->
                        Column {
                            DayHeaderSkeleton(index = day)
                            repeat(rows) { LedgerRowSkeleton(index = day * 2 + it, divider = it < rows - 1) }
                        }
                    }
                }
            }
        },
        content = {},
    )
}

@Composable
private fun LedgerList(
    content: LedgerContent,
    month: YearMonth,
    filter: StatementFilter,
    searching: Boolean,
    showsMonth: Boolean,
    scrollHandled: Int,
    selectedId: String?,
    listState: LazyListState,
    onExecuteIntent: (Intent<LedgerIntentReceiver>) -> Unit,
    fullScreen: Boolean,
    onOpenEntry: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val items by rememberUpdatedState(content.items)
    val request = content.scroll
    LaunchedEffect(request.id) {
        if (request.id > scrollHandled) {
            val index = scrollIndexOf(items, request.target)
            listState.scrollToItem(if (index < 0) 0 else index + LEADING_ITEMS)
            onExecuteIntent(LedgerIntent.ScrollHandled(request.id))
        }
    }
    val todayIndex = remember(content.items) {
        content.items.indexOfFirst { it is LedgerListItem.DayHeader && it.today }
            .takeIf { it >= 0 }?.plus(LEADING_ITEMS)
    }
    val nextHeaderIndex = remember(content.items) {
        val today = content.items.indexOfFirst { it is LedgerListItem.DayHeader && it.today }
        val next = if (today < 0) -1 else content.items.drop(today + 1).indexOfFirst {
            it is LedgerListItem.DayHeader || it is LedgerListItem.GroupHeader
        }
        next.takeIf { it >= 0 }?.plus(today + 1 + LEADING_ITEMS)
    }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val table = LedgerTableLevel.fromWidth(maxWidth) != LedgerTableLevel.Narrow && maxHeight >= tableMinHeight
        val todayAbove by remember(todayIndex, nextHeaderIndex) {
            derivedStateOf {
                val target = todayIndex
                when {
                    target == null -> null
                    nextHeaderIndex != null && listState.firstVisibleItemIndex >= nextHeaderIndex -> true
                    (listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) < target -> false
                    else -> null
                }
            }
        }
        var wasTable by remember { mutableStateOf(table) }
        LaunchedEffect(table) {
            // Opening the side panel can turn the table into the taller list, pushing the chosen row out of view.
            if (wasTable && !table) listState.keepVisible(content.items, selectedId)
            wasTable = table
        }
        if (table) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
            ) {
                Summary(content = content, filter = filter, searching = searching)
                LedgerTable(modifier = Modifier.weight(1f).fillMaxWidth(), state = listState) { level ->
                    content.items.forEach { item ->
                        tableItem(
                            item = item,
                            level = level,
                            content = content,
                            selectedId = selectedId,
                            onExecuteIntent = onExecuteIntent,
                            onOpenEntry = onOpenEntry,
                        )
                    }
                }
            }
        } else {
            SwipeList(
                modifier = Modifier.fillMaxSize(),
                content = content,
                month = month,
                filter = filter,
                searching = searching,
                showsMonth = showsMonth,
                selectedId = selectedId,
                listState = listState,
                onExecuteIntent = onExecuteIntent,
                fullScreen = fullScreen,
                onOpenEntry = onOpenEntry,
            )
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

private suspend fun LazyListState.keepVisible(items: List<LedgerListItem>, entryId: String?) {
    val index = items.indexOfFirst {
        entryId != null &&
            ((it as? LedgerListItem.Entry)?.entry?.id == entryId ||
                (it as? LedgerListItem.GroupEntry)?.entry?.id == entryId)
    }
    if (index < 0) return
    withFrameNanos {}
    val layout = layoutInfo
    val visible = layout.visibleItemsInfo.any {
        it.key == items[index].key && it.offset >= 0 && it.offset + it.size <= layout.viewportEndOffset
    }
    if (!visible) scrollToItem(index + LEADING_ITEMS, -layout.viewportSize.height / 2)
}

internal fun scrollIndexOf(items: List<LedgerListItem>, target: ScrollTarget): Int = when (target) {
    ScrollTarget.Top -> -1
    ScrollTarget.Today -> items.indexOfFirst { it is LedgerListItem.DayHeader && it.today }
    is ScrollTarget.Day -> {
        val group = items.indexOfFirst { it is LedgerListItem.GroupHeader }
        if (target.date.day == 1 && group >= 0) {
            group
        } else {
            val headers = items.withIndex().filter { it.value is LedgerListItem.DayHeader }
            val hit = headers.firstOrNull { (it.value as LedgerListItem.DayHeader).date <= target.date }
                ?: headers.lastOrNull()
            hit?.index ?: -1
        }
    }
}

@Composable
private fun SwipeList(
    modifier: Modifier = Modifier,
    content: LedgerContent,
    month: YearMonth,
    filter: StatementFilter,
    searching: Boolean,
    showsMonth: Boolean,
    selectedId: String?,
    listState: LazyListState,
    onExecuteIntent: (Intent<LedgerIntentReceiver>) -> Unit,
    fullScreen: Boolean,
    onOpenEntry: (String) -> Unit,
) {
    SwipeBetween(
        modifier = modifier,
        contentKey = content.month,
        previousLabel = previousMonthName(month),
        nextLabel = nextMonthName(month),
        enabled = showsMonth,
        minEdge = if (fullScreen) VelorTheme.sizing.controlMd else VelorTheme.spacing.lg,
        onPrevious = { onExecuteIntent(LedgerIntent.PreviousMonth) },
        onNext = { onExecuteIntent(LedgerIntent.NextMonth) },
    ) {
        val follow = Modifier.followsSwipe()
        LazyColumn(modifier = Modifier.fillMaxSize(), state = listState) {
            item(key = "summary", contentType = "summary") {
                Summary(content = content, filter = filter, searching = searching)
            }
            content.items.forEach { item ->
                listItem(
                    item = item,
                    modifier = follow,
                    content = content,
                    selectedId = selectedId,
                    onExecuteIntent = onExecuteIntent,
                    onOpenEntry = onOpenEntry,
                )
            }
        }
    }
}

@Composable
private fun Month(
    modifier: Modifier = Modifier,
    month: YearMonth,
    onExecuteIntent: (Intent<LedgerIntentReceiver>) -> Unit,
    onPickMonth: () -> Unit,
    compact: Boolean = false,
    currentYear: Int? = null,
) {
    MonthSwitcher(
        modifier = modifier,
        compact = compact,
        label = if (compact) shortMonthLabel(month, currentYear) else monthYearLabel(month),
        onPrevious = { onExecuteIntent(LedgerIntent.PreviousMonth) },
        onNext = { onExecuteIntent(LedgerIntent.NextMonth) },
        onLabelClick = onPickMonth,
        labelDescription = stringResource(
            Res.string.ledger_month_description,
            fullMonthName(month.month.ordinal + 1),
            month.year,
        ),
    )
}

@Composable
private fun Summary(content: LedgerContent, filter: StatementFilter, searching: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
        if (!searching) MonthSummary(content)
        if (content.hasOtherCurrencies) CurrencyScopeNote(currencyCode = content.currencyCode)
        val results = content.searchSummary
        if (results != null) {
            SearchCount(summary = results, currencyCode = content.currencyCode)
        } else if (!content.monthWide && !content.showsResults) {
            listScopeText(filter, content.today)?.let {
                Text(text = it, variant = TextVariant.Caption, color = VelorTheme.colors.muted)
            }
        }
    }
}

@Composable
private fun MonthSummary(content: LedgerContent) {
    AmountPair(
        startLabel = stringResource(Res.string.ledger_expense),
        startCents = content.expenseCents,
        endLabel = stringResource(Res.string.ledger_result),
        endCents = content.resultCents,
        currencyCode = content.currencyCode,
        endNote = if (content.hasForecast) {
            {
                Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                    Text(
                        text = stringResource(Res.string.ledger_forecast),
                        variant = TextVariant.Caption,
                        maxLines = 1,
                    )
                    MoneyText(
                        cents = content.forecastResultCents,
                        currencyCode = content.currencyCode,
                        type = MoneyType.Muted,
                        variant = TextVariant.MonoCaption,
                    )
                }
            }
        } else {
            null
        },
    )
}

@Composable
private fun SearchCount(summary: SearchSummary, currencyCode: String) {
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = pluralStringResource(Res.plurals.ledger_search_count, summary.count, summary.count),
            variant = TextVariant.BodySmall,
            color = VelorTheme.colors.muted,
        )
        summary.totalCents?.let {
            MoneyText(
                cents = it,
                currencyCode = currencyCode,
                variant = TextVariant.AmountSmall,
                showSign = true,
            )
        }
    }
}

@Composable
private fun FutureSection(
    modifier: Modifier = Modifier,
    item: LedgerListItem.FutureHeader,
    currencyCode: String,
    onExecuteIntent: (Intent<LedgerIntentReceiver>) -> Unit,
) {
    CollapsibleSection(
        modifier = modifier,
        title = stringResource(Res.string.ledger_upcoming),
        count = item.count,
        icon = DesignSystemRes.drawable.ic_clock,
        expanded = item.expanded,
        onExpandedChange = { onExecuteIntent(LedgerIntent.SetFutureExpanded(it)) },
        trailing = item.totalCents?.let { cents ->
            {
                MoneyText(
                    cents = cents,
                    currencyCode = currencyCode,
                    type = MoneyType.Muted,
                    variant = TextVariant.AmountSmall,
                    showSign = true,
                )
            }
        },
        content = {},
    )
}

@Composable
private fun listScopeText(filter: StatementFilter, today: LocalDate): String? =
    if (filter == StatementFilter.TO_RESOLVE) {
        stringResource(Res.string.ledger_until_end_of, monthInSentence(today.yearMonth))
    } else {
        null
    }

private fun LazyListScope.tableItem(
    item: LedgerListItem,
    level: LedgerTableLevel,
    content: LedgerContent,
    selectedId: String?,
    onExecuteIntent: (Intent<LedgerIntentReceiver>) -> Unit,
    onOpenEntry: (String) -> Unit,
) {
    when (item) {
        is LedgerListItem.DayHeader -> stickyHeader(key = item.key, contentType = "day") {
            LedgerTableDayHeader(
                date = item.date,
                today = content.today,
                showMonth = !content.monthWide,
                totalCents = item.totalCents,
                currencyCode = content.currencyCode,
                otherTotals = item.otherTotals,
                balanceCents = item.balanceCents,
            )
        }
        is LedgerListItem.Entry -> item(key = item.key, contentType = "row") {
            LedgerEntryTableRow(
                modifier = Modifier.sectionGap(item.endsSection),
                divider = !item.endsSection,
                level = level,
                entry = item.entry,
                onPay = { onExecuteIntent(LedgerIntent.PayEntry(item.entry.id)) },
                onMarkPending = { onExecuteIntent(LedgerIntent.MarkEntryPending(item.entry.id)) },
                selected = item.entry.id == selectedId,
                onClick = { onOpenEntry(item.entry.id) },
            )
        }
        is LedgerListItem.GroupHeader -> stickyHeader(key = item.key, contentType = "group") {
            LedgerTableDayHeader(
                label = groupTitle(item.purchaseMonth),
                totalCents = item.totalCents,
                currencyCode = content.currencyCode,
                otherTotals = item.otherTotals,
            )
        }
        is LedgerListItem.GroupEntry -> item(key = item.key, contentType = "group-row") {
            GroupEntryTableRow(
                modifier = Modifier.sectionGap(item.endsSection),
                divider = !item.endsSection,
                level = level,
                entry = item.entry,
                onPay = { onExecuteIntent(LedgerIntent.PayEntry(item.entry.id)) },
                onMarkPending = { onExecuteIntent(LedgerIntent.MarkEntryPending(item.entry.id)) },
                selected = item.entry.id == selectedId,
                onClick = { onOpenEntry(item.entry.id) },
            )
        }
        is LedgerListItem.FutureHeader -> stickyHeader(key = item.key, contentType = "future") {
            FutureSection(
                modifier = Modifier.background(VelorTheme.colors.surface).padding(horizontal = VelorTheme.spacing.md),
                item = item,
                currencyCode = content.currencyCode,
                onExecuteIntent = onExecuteIntent,
            )
        }
        LedgerListItem.EmptyToday -> item(key = item.key, contentType = "empty") {
            EmptyLine(
                text = stringResource(Res.string.ledger_empty_today),
                modifier = Modifier.sectionGap(true),
                inset = VelorTheme.spacing.md,
            )
        }
        is LedgerListItem.Empty -> item(key = item.key, contentType = "empty") {
            EmptyLine(emptyText(item.reason), inset = VelorTheme.spacing.md)
        }
    }
}

@Composable
private fun emptyText(reason: EmptyReason): String = stringResource(
    when (reason) {
        EmptyReason.Month -> Res.string.ledger_empty_month
        EmptyReason.NoResults -> Res.string.ledger_empty_search
        EmptyReason.AllResolved -> Res.string.ledger_empty_resolved
        EmptyReason.NoIncome -> Res.string.ledger_empty_income
        EmptyReason.NoExpense -> Res.string.ledger_empty_expense
    },
)

@Composable
private fun Filters(
    modifier: Modifier = Modifier,
    selected: StatementFilter,
    onSelect: (StatementFilter) -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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
                leadingIcon = when (filter) {
                    StatementFilter.ALL -> null
                    StatementFilter.TO_RESOLVE -> DesignSystemRes.drawable.ic_clock
                    StatementFilter.INCOME -> DesignSystemRes.drawable.ic_flow_income
                    StatementFilter.EXPENSE -> DesignSystemRes.drawable.ic_flow_expense
                },
                iconTint = when (filter) {
                    StatementFilter.INCOME -> VelorTheme.colors.flowIncome
                    StatementFilter.EXPENSE -> VelorTheme.colors.flowExpense
                    else -> VelorTheme.colors.muted
                },
                onClick = { onSelect(filter) },
            )
        }
    }
}

private fun LazyListScope.listItem(
    item: LedgerListItem,
    modifier: Modifier,
    content: LedgerContent,
    selectedId: String?,
    onExecuteIntent: (Intent<LedgerIntentReceiver>) -> Unit,
    onOpenEntry: (String) -> Unit,
) {
    val contentType = item::class
    when (item) {
        is LedgerListItem.DayHeader -> stickyHeader(key = item.key, contentType = contentType) {
            DayHeader(
                modifier = modifier,
                date = item.date,
                today = content.today,
                showMonth = !content.monthWide,
                totalCents = item.totalCents,
                currencyCode = content.currencyCode,
                otherTotals = item.otherTotals,
                balanceCents = item.balanceCents,
            )
        }
        is LedgerListItem.Entry -> item(key = item.key, contentType = contentType) {
            LedgerEntryRow(
                modifier = modifier.sectionGap(item.endsSection),
                divider = !item.endsSection,
                entry = item.entry,
                onPay = { onExecuteIntent(LedgerIntent.PayEntry(item.entry.id)) },
                onMarkPending = { onExecuteIntent(LedgerIntent.MarkEntryPending(item.entry.id)) },
                selected = item.entry.id == selectedId,
                onClick = { onOpenEntry(item.entry.id) },
            )
        }
        is LedgerListItem.GroupHeader -> stickyHeader(key = item.key, contentType = contentType) {
            DayHeader(
                modifier = modifier,
                label = groupTitle(item.purchaseMonth),
                totalCents = item.totalCents,
                currencyCode = content.currencyCode,
                otherTotals = item.otherTotals,
            )
        }
        is LedgerListItem.GroupEntry -> item(key = item.key, contentType = contentType) {
            GroupEntryRow(
                modifier = modifier.sectionGap(item.endsSection),
                divider = !item.endsSection,
                entry = item.entry,
                onPay = { onExecuteIntent(LedgerIntent.PayEntry(item.entry.id)) },
                onMarkPending = { onExecuteIntent(LedgerIntent.MarkEntryPending(item.entry.id)) },
                selected = item.entry.id == selectedId,
                onClick = { onOpenEntry(item.entry.id) },
            )
        }
        is LedgerListItem.FutureHeader -> stickyHeader(key = item.key, contentType = contentType) {
            FutureSection(
                modifier = modifier.background(VelorTheme.colors.bg),
                item = item,
                currencyCode = content.currencyCode,
                onExecuteIntent = onExecuteIntent,
            )
        }
        LedgerListItem.EmptyToday -> item(key = item.key, contentType = contentType) {
            EmptyLine(stringResource(Res.string.ledger_empty_today), modifier = modifier.sectionGap(true))
        }
        is LedgerListItem.Empty -> item(key = item.key, contentType = contentType) {
            EmptyLine(emptyText(item.reason), modifier = modifier)
        }
    }
}

// Padding on the last row rather than a list item of its own, so list indices and the pinned header stay as they are.
private fun Modifier.sectionGap(endsSection: Boolean): Modifier =
    if (endsSection) padding(bottom = sectionSpacing) else this

@Composable
private fun groupTitle(purchaseMonth: YearMonth): String {
    return stringResource(Res.string.ledger_group_title, monthInSentence(purchaseMonth))
}

@Composable
private fun EmptyLine(text: String, modifier: Modifier = Modifier, inset: Dp = VelorTheme.spacing.xxs) {
    Text(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = VelorTheme.spacing.md, horizontal = inset),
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
                content = LedgerContent(
                    expenseCents = 376972,
                    resultCents = 320000,
                    forecastResultCents = 280000,
                    currencyCode = DEFAULT_CURRENCY_CODE,
                    hasOtherCurrencies = false,
                    today = today,
                    month = YearMonth(2026, 12),
                    items = listOf(
                        LedgerListItem.DayHeader(today, today = true, totalCents = null, balanceCents = 1245030),
                        LedgerListItem.EmptyToday,
                    ),
                    monthWide = true,
                    scroll = ScrollRequest(1, ScrollTarget.Today),
                    showsResults = false,
                    searchSummary = null,
                ),
            ),
        )
    }
}

@Composable
@PreviewLightDark
private fun LoadingPreview() {
    VelorTheme {
        LedgerScreen(uiState = LedgerUiState(month = YearMonth(2026, 12)))
    }
}
