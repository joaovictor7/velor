package app.velor.feature.transactions.presentation.ui.ledger

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.empty.ErrorState
import app.velor.core.designsystem.component.header.MonthPickerSheet
import app.velor.core.designsystem.component.ledger.OverduePaymentDialog
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.scaffold.ListDetailLayout
import app.velor.core.designsystem.composition.BackInterceptor
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.extension.SideArrowShortcutsEffect
import app.velor.core.designsystem.extension.escapeGoesBack
import app.velor.core.designsystem.extension.rememberKeyboardOpen
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navstack.OnTabReselected
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerContent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerIntent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerIntentReceiver
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerListItem
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerStatus
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerUiEvent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerUiState
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.ScrollRequest
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.ScrollTarget
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.ledger_error_text
import app.velor.feature.transactions.resources.ledger_error_title
import app.velor.feature.transactions.resources.ledger_pick_month
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.stringResource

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
    val scrollState = rememberLedgerScrollState()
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
            { docked -> if (docked || onTop) detail(selectedId, docked) }
        } else {
            null
        },
    ) {
        ContentContainer(
            modifier = Modifier.fillMaxSize(),
            maxWidth = if (compact) VelorTheme.sizing.maxWidthContent else VelorTheme.sizing.maxWidthColumns,
            header = {
                LedgerHeader(
                    month = uiState.month,
                    showsMonth = uiState.showsMonth,
                    loading = uiState.status == LedgerStatus.Loading,
                    searching = uiState.searching,
                    compact = compact,
                    currentYear = uiState.content?.today?.year,
                    onBack = onBack,
                    onExecuteIntent = onExecuteIntent,
                    onPickMonth = { pickingMonth = true },
                )
            },
        ) {
            if (uiState.searching) {
                LedgerSearchField(
                    query = uiState.query,
                    autoFocus = selectedId == null,
                    onExecuteIntent = onExecuteIntent,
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
                    LedgerFilters(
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
                            scrollState = scrollState,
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
