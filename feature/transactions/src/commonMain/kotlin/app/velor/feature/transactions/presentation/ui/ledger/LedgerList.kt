package app.velor.feature.transactions.presentation.ui.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.velor.core.designsystem.component.ledger.LedgerTable
import app.velor.core.designsystem.component.ledger.TodayPill
import app.velor.core.designsystem.component.ledger.enums.LedgerTableLevel
import app.velor.core.designsystem.component.swipe.SwipeBetween
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.nextMonthName
import app.velor.core.designsystem.util.previousMonthName
import app.velor.core.domain.finance.rule.StatementFilter
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerContent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerIntent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerIntentReceiver
import kotlinx.coroutines.launch
import kotlinx.datetime.YearMonth

private val tableMinHeight = VelorTheme.sizing.maxHeightList

@Composable
internal fun LedgerList(
    content: LedgerContent,
    month: YearMonth,
    filter: StatementFilter,
    searching: Boolean,
    showsMonth: Boolean,
    scrollHandled: Int,
    selectedId: String?,
    scrollState: LedgerScrollState,
    onExecuteIntent: (Intent<LedgerIntentReceiver>) -> Unit,
    fullScreen: Boolean,
    onOpenEntry: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val items by rememberUpdatedState(content.items)
    val request = content.scroll
    LaunchedEffect(request.id) {
        if (request.id > scrollHandled) {
            scrollState.scrollTo(items, request.target)
            onExecuteIntent(LedgerIntent.ScrollHandled(request.id))
        }
    }
    val todayIndex = remember(content.items) { scrollState.todayIndex(content.items) }
    val nextHeaderIndex = remember(content.items) { scrollState.nextHeaderIndex(content.items) }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val table = LedgerTableLevel.fromWidth(maxWidth) != LedgerTableLevel.Narrow && maxHeight >= tableMinHeight
        val todayAbove by scrollState.todayAbove(todayIndex, nextHeaderIndex)
        var wasTable by remember { mutableStateOf(table) }
        LaunchedEffect(table) {
            if (wasTable && !table) scrollState.keepVisible(content.items, selectedId)
            wasTable = table
        }
        if (table) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
            ) {
                LedgerSummary(content = content, filter = filter, searching = searching)
                LedgerTable(modifier = Modifier.weight(1f).fillMaxWidth(), state = scrollState.list) { level ->
                    ledgerItems(
                        level = level,
                        content = content,
                        selectedId = selectedId,
                        onExecuteIntent = onExecuteIntent,
                        onOpenEntry = onOpenEntry,
                    )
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
                listState = scrollState.list,
                onExecuteIntent = onExecuteIntent,
                fullScreen = fullScreen,
                onOpenEntry = onOpenEntry,
            )
        }
        todayAbove?.let { above ->
            TodayPill(
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = VelorTheme.spacing.md),
                above = above,
                onClick = { scope.launch { todayIndex?.let { scrollState.animateTo(it) } } },
            )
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
                LedgerSummary(content = content, filter = filter, searching = searching)
            }
            ledgerItems(
                level = null,
                modifier = follow,
                content = content,
                selectedId = selectedId,
                onExecuteIntent = onExecuteIntent,
                onOpenEntry = onOpenEntry,
            )
        }
    }
}
