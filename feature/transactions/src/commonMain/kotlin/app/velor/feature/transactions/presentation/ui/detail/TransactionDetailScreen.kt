package app.velor.feature.transactions.presentation.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.common.extension.fromDateToString
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.dialog.ConfirmDialog
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.LedgerEntryKind
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.designsystem.component.ledger.amountType
import app.velor.core.designsystem.component.ledger.displayTitle
import app.velor.core.designsystem.component.ledger.repetitionText
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.category.CategoryBadge
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.skeleton.LedgerRowSkeleton
import app.velor.core.designsystem.component.skeleton.Skeleton
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.BackInterceptor
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.dayLabel
import app.velor.core.designsystem.util.formatBrl
import app.velor.core.domain.finance.rule.SeriesImpact
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.DetailStatus
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransactionDetailIntent
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransactionDetailIntentReceiver
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransactionDetailUiEvent
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransactionDetailUiState
import app.velor.feature.transactions.presentation.ui.series.SeriesScopeSheet
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.detail_account
import app.velor.feature.transactions.resources.detail_account_from
import app.velor.feature.transactions.resources.detail_account_to
import app.velor.feature.transactions.resources.detail_category
import app.velor.feature.transactions.resources.detail_date
import app.velor.feature.transactions.resources.detail_delete
import app.velor.feature.transactions.resources.detail_duplicate
import app.velor.feature.transactions.resources.detail_edit
import app.velor.feature.transactions.resources.detail_mark_paid
import app.velor.feature.transactions.resources.detail_mark_pending
import app.velor.feature.transactions.resources.detail_mark_received
import app.velor.feature.transactions.resources.detail_not_found
import app.velor.feature.transactions.resources.detail_out_of_calc
import app.velor.feature.transactions.resources.detail_repetition
import app.velor.feature.transactions.resources.detail_status
import app.velor.feature.transactions.resources.detail_status_on_invoice
import app.velor.feature.transactions.resources.detail_status_overdue
import app.velor.feature.transactions.resources.detail_status_paid
import app.velor.feature.transactions.resources.detail_status_pending
import app.velor.feature.transactions.resources.detail_status_receivable
import app.velor.feature.transactions.resources.detail_take_off_statement
import app.velor.feature.transactions.resources.detail_status_received
import app.velor.feature.transactions.resources.detail_stop_repeating
import app.velor.feature.transactions.resources.detail_title
import app.velor.feature.transactions.resources.ledger_error_text
import app.velor.feature.transactions.resources.series_delete_all_balance
import app.velor.feature.transactions.resources.series_delete_all_balance_account
import app.velor.feature.transactions.resources.series_delete_all_balance_same
import app.velor.feature.transactions.resources.series_delete_all_confirm
import app.velor.feature.transactions.resources.series_delete_all_count
import app.velor.feature.transactions.resources.series_delete_all_paid
import app.velor.feature.transactions.resources.series_delete_all_title
import app.velor.feature.transactions.resources.ledger_error_title
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.designsystem.resources.money_hidden
import app.velor.core.ui.resources.cancel
import app.velor.core.ui.resources.Res as UiRes
import app.velor.core.ui.resources.try_again

private val contentMaxWidth = VelorTheme.sizing.maxWidthContent

@Composable
internal fun TransactionDetailScreen(
    uiState: TransactionDetailUiState,
    uiEvent: Flow<TransactionDetailUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<TransactionDetailIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    onBack: () -> Unit = {},
) {
    UiEventsObserver(uiEvent) { event ->
        when (event) {
            is TransactionDetailUiEvent.NavigateTo -> onNavigate(event.navigationModel)
        }
    }
    LaunchedEffect(uiState.closed) {
        if (uiState.closed) {
            onBack()
            onExecuteIntent(TransactionDetailIntent.CloseHandled)
        }
    }
    BackInterceptor(enabled = uiState.busy, onBack = {})
    AppScaffold(
        topBar = {
            ContentContainer(
                maxWidth = contentMaxWidth,
                header = {
                    ScreenHeader(
                        title = stringResource(Res.string.detail_title),
                        compact = true,
                        onBack = { if (!uiState.busy) onBack() },
                    )
                },
            )
        },
    ) {
        ContentContainer(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            maxWidth = contentMaxWidth,
        ) {
            when (uiState.status) {
                DetailStatus.Loading -> Skeleton(
                    loading = true,
                    placeholder = { Column { repeat(2) { LedgerRowSkeleton(index = it) } } },
                    content = {},
                )
                DetailStatus.NotFound -> EmptyState(title = stringResource(Res.string.detail_not_found))
                DetailStatus.Error -> EmptyState(
                    title = stringResource(Res.string.ledger_error_title),
                    text = stringResource(Res.string.ledger_error_text),
                    action = {
                        Button(
                            text = stringResource(UiRes.string.try_again),
                            onClick = { onExecuteIntent(TransactionDetailIntent.Retry) },
                        )
                    },
                )
                DetailStatus.Ready -> uiState.entry?.let { entry ->
                    DetailContent(
                        entry = entry,
                        canChangeSeries = uiState.canChangeSeries,
                        canStop = uiState.impact?.canStop == true,
                        busy = uiState.busy,
                        onExecuteIntent = onExecuteIntent,
                    )
                }
            }
        }
    }
    val sheet = uiState.sheet
    val impact = uiState.impact
    if (uiState.confirmDeleteAll && impact != null) {
        ConfirmDialog(
            title = stringResource(Res.string.series_delete_all_title),
            text = deleteAllText(impact),
            confirmLabel = stringResource(Res.string.series_delete_all_confirm),
            dismissLabel = stringResource(UiRes.string.cancel),
            destructive = true,
            onConfirm = { onExecuteIntent(TransactionDetailIntent.ConfirmDeleteAll) },
            onDismiss = { onExecuteIntent(TransactionDetailIntent.DismissDeleteAll) },
        )
    }
    if (sheet != null && impact != null) {
        SeriesScopeSheet(
            action = sheet,
            impact = impact,
            onSelect = { onExecuteIntent(TransactionDetailIntent.SelectScope(it)) },
            onDismiss = { onExecuteIntent(TransactionDetailIntent.DismissSheet) },
        )
    }
}

@Composable
private fun deleteAllText(impact: SeriesImpact): String {
    val parts = mutableListOf(
        pluralStringResource(Res.plurals.series_delete_all_count, impact.seriesCount, impact.seriesCount),
    )
    if (impact.seriesSettled > 0) {
        parts += pluralStringResource(Res.plurals.series_delete_all_paid, impact.seriesSettled, impact.seriesSettled)
    }
    val hidden = LocalPrivacy.current
    val hiddenText = stringResource(DesignSystemRes.string.money_hidden).lowercase()
    fun money(cents: Long) = if (hidden) hiddenText else formatBrl(cents, showPlus = true)
    parts += when {
        impact.balanceChangeIfDeletedCents != 0L ->
            stringResource(Res.string.series_delete_all_balance, money(impact.balanceChangeIfDeletedCents))
        impact.balanceChangeOutsideTotalCents != 0L ->
            stringResource(Res.string.series_delete_all_balance_account, money(impact.balanceChangeOutsideTotalCents))
        else -> stringResource(Res.string.series_delete_all_balance_same)
    }
    return parts.joinToString(" ")
}

@Composable
private fun DetailContent(
    entry: LedgerEntry,
    canChangeSeries: Boolean,
    canStop: Boolean,
    busy: Boolean,
    onExecuteIntent: (Intent<TransactionDetailIntentReceiver>) -> Unit,
) {
    val colors = VelorTheme.colors
    Column(
        modifier = Modifier.padding(bottom = VelorTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
        ) {
            val icon = entry.icon
            if (icon != null) {
                CategoryBadge(icon = icon, size = SiglaSize.Large)
            } else {
                Sigla(text = entry.sigla, size = SiglaSize.Large)
            }
            Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
                Text(text = entry.displayTitle(), variant = TextVariant.Title)
                entry.categoryName?.let { Text(text = it, variant = TextVariant.BodySmall, color = colors.muted) }
            }
        }
        MoneyText(
            cents = entry.amountCents,
            type = entry.amountType(),
            variant = TextVariant.AmountLarge,
            showSign = entry.signed,
        )
        Column {
            Divider()
            InfoRow(
                label = stringResource(Res.string.detail_status),
                value = entry.statusText(),
                color = entry.statusColor(),
            )
            InfoRow(label = stringResource(Res.string.detail_date), value = entry.date.fullLabel())
            if (entry.kind == LedgerEntryKind.Transfer) {
                InfoRow(label = stringResource(Res.string.detail_account_from), value = entry.accountName)
                entry.counterAccountName?.let {
                    InfoRow(label = stringResource(Res.string.detail_account_to), value = it)
                }
            } else {
                InfoRow(label = stringResource(Res.string.detail_account), value = entry.accountName)
            }
            entry.categoryName?.let { InfoRow(label = stringResource(Res.string.detail_category), value = it) }
            entry.repetitionText()?.let { InfoRow(label = stringResource(Res.string.detail_repetition), value = it) }
        }
        Actions(
            entry = entry,
            canChangeSeries = canChangeSeries,
            canStop = canStop,
            busy = busy,
            onExecuteIntent = onExecuteIntent,
        )
    }
}

@Composable
private fun Actions(
    entry: LedgerEntry,
    canChangeSeries: Boolean,
    canStop: Boolean,
    busy: Boolean,
    onExecuteIntent: (Intent<TransactionDetailIntentReceiver>) -> Unit,
) {
    val settled = entry.status == LedgerEntryStatus.Settled
    val onInvoice = entry.status == LedgerEntryStatus.OnInvoice
    val adjustment = entry.kind == LedgerEntryKind.Adjustment
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        if (!adjustment && (settled || onInvoice || entry.canPay)) {
            Button(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(
                    when {
                        onInvoice -> Res.string.detail_take_off_statement
                        settled -> Res.string.detail_mark_pending
                        entry.kind == LedgerEntryKind.Income -> Res.string.detail_mark_received
                        else -> Res.string.detail_mark_paid
                    },
                ),
                enabled = !busy,
                onClick = { onExecuteIntent(TransactionDetailIntent.TogglePaid) },
            )
        }
        val inSeries = entry.seriesId != null
        if (entry.simple || inSeries) {
            Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                if (entry.simple || canChangeSeries) {
                    Button(
                        modifier = Modifier.weight(1f),
                        text = stringResource(Res.string.detail_edit),
                        variant = ButtonVariant.Secondary,
                        enabled = !busy,
                        onClick = { onExecuteIntent(TransactionDetailIntent.Edit) },
                    )
                }
                Button(
                    modifier = Modifier.weight(1f),
                    text = stringResource(Res.string.detail_duplicate),
                    variant = ButtonVariant.Secondary,
                    enabled = !busy,
                    onClick = { onExecuteIntent(TransactionDetailIntent.Duplicate) },
                )
            }
        }
        if (inSeries && canStop && entry.monthly) {
            Button(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(Res.string.detail_stop_repeating),
                variant = ButtonVariant.Secondary,
                enabled = !busy,
                onClick = { onExecuteIntent(TransactionDetailIntent.StopRepeating) },
            )
        }
        if (entry.simple || adjustment || canChangeSeries) {
            Button(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(Res.string.detail_delete),
                variant = ButtonVariant.Destructive,
                enabled = !busy,
                onClick = { onExecuteIntent(TransactionDetailIntent.Delete) },
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, color: Color = Color.Unspecified) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = VelorTheme.spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text = label,
                variant = TextVariant.BodySmall,
                color = VelorTheme.colors.muted,
            )
            Text(modifier = Modifier.weight(2f), text = value, variant = TextVariant.BodyMedium, color = color)
        }
        Divider()
    }
}

@Composable
private fun LedgerEntry.statusText(): String {
    val text = stringResource(
        when {
            status == LedgerEntryStatus.Settled ->
                if (kind == LedgerEntryKind.Income) Res.string.detail_status_received else Res.string.detail_status_paid
            status == LedgerEntryStatus.OnInvoice -> Res.string.detail_status_on_invoice
            status == LedgerEntryStatus.Overdue -> Res.string.detail_status_overdue
            kind == LedgerEntryKind.Income -> Res.string.detail_status_receivable
            else -> Res.string.detail_status_pending
        },
    )
    return if (outOfCalc) "$text · ${stringResource(Res.string.detail_out_of_calc)}" else text
}

@Composable
private fun LedgerEntry.statusColor(): Color = when (status) {
    LedgerEntryStatus.Pending ->
        if (kind == LedgerEntryKind.Income) VelorTheme.colors.income else VelorTheme.colors.expense
    LedgerEntryStatus.Overdue -> VelorTheme.colors.expense
    LedgerEntryStatus.OnInvoice -> VelorTheme.colors.accent
    LedgerEntryStatus.Settled -> Color.Unspecified
}

@Composable
private fun LocalDate.fullLabel(): String = "${dayLabel(this)}, ${fromDateToString("dd/MM/yyyy")}"

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        TransactionDetailScreen(
            uiState = TransactionDetailUiState(
                status = DetailStatus.Ready,
                entry = LedgerEntry(
                    id = "1", kind = LedgerEntryKind.Expense, sigla = "SU", description = "Mercado",
                    categoryName = "Supermercado", accountName = "Nubank", counterAccountName = null,
                    amountCents = -18742, signed = true, date = LocalDate(2026, 12, 18),
                    status = LedgerEntryStatus.Pending, installmentNumber = null, installmentCount = null,
                    monthly = false, outOfCalc = false, canPay = true, simple = true, showAccount = true,
                ),
            ),
        )
    }
}
