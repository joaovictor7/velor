package app.velor.feature.transactions.presentation.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.badge.StatusBadge
import app.velor.core.designsystem.component.badge.UnsentNote
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonSize
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.dialog.ConfirmDialog
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.empty.ErrorState
import app.velor.core.designsystem.component.info.InfoRow
import app.velor.core.designsystem.component.chip.ActionChip
import app.velor.core.designsystem.resources.ic_hash
import app.velor.core.domain.finance.model.Tag
import app.velor.feature.transactions.resources.tx_tags
import app.velor.feature.transactions.resources.tx_tags_open
import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.LedgerEntryKind
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.designsystem.component.ledger.OverduePaymentDialog
import app.velor.core.designsystem.component.ledger.amountType
import app.velor.core.designsystem.component.ledger.displayTitle
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.progress.InstallmentMarks
import app.velor.core.designsystem.component.category.CategoryBadge
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.skeleton.InfoRowSkeleton
import app.velor.core.designsystem.component.skeleton.Skeleton
import app.velor.core.designsystem.component.skeleton.SkeletonBox
import app.velor.core.designsystem.component.skeleton.SkeletonSquare
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.dayMonthText
import app.velor.core.designsystem.util.shortWeekdayName
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.designsystem.util.formatMoney
import app.velor.core.domain.finance.rule.EntryDue
import app.velor.core.domain.finance.rule.EntryOutcome
import app.velor.core.domain.finance.rule.EntryState
import app.velor.core.domain.finance.rule.SeriesImpact
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.transactions.presentation.mapper.detailStatuses
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.DetailStatus
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransactionDetailIntent
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransactionDetailIntentReceiver
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransactionDetailUiEvent
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransactionDetailUiState
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransferAmounts
import app.velor.feature.transactions.presentation.ui.series.SeriesScopeSheet
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.detail_account
import app.velor.feature.transactions.resources.detail_account_from
import app.velor.feature.transactions.resources.detail_account_to
import app.velor.feature.transactions.resources.detail_date
import app.velor.feature.transactions.resources.detail_installment_manual
import app.velor.feature.transactions.resources.detail_delete
import app.velor.feature.transactions.resources.detail_duplicate
import app.velor.feature.transactions.resources.detail_edit
import app.velor.feature.transactions.resources.detail_mark_paid
import app.velor.feature.transactions.resources.detail_mark_pending
import app.velor.feature.transactions.resources.detail_mark_received
import app.velor.feature.transactions.resources.detail_not_found
import app.velor.feature.transactions.resources.detail_awaits_statement_note
import app.velor.feature.transactions.resources.detail_off_statement_note
import app.velor.feature.transactions.resources.detail_return_to_statement
import app.velor.feature.transactions.resources.detail_on_statement_note
import app.velor.feature.transactions.resources.detail_repetition
import app.velor.feature.transactions.resources.detail_take_off_statement
import app.velor.feature.transactions.resources.tx_series_title_installment
import app.velor.feature.transactions.resources.tx_series_title_monthly
import app.velor.feature.transactions.resources.tx_series_title_yearly
import app.velor.feature.transactions.resources.detail_stop_repeating
import app.velor.feature.transactions.resources.detail_transfer_received
import app.velor.feature.transactions.resources.detail_transfer_sent
import app.velor.feature.transactions.resources.detail_see_sync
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
import app.velor.core.designsystem.resources.ic_calendar
import app.velor.core.designsystem.resources.ic_check
import app.velor.core.designsystem.resources.ic_clock
import app.velor.core.designsystem.resources.ic_duplicate
import app.velor.core.designsystem.resources.ic_edit
import app.velor.core.designsystem.resources.ic_invoice
import app.velor.core.designsystem.resources.ic_recurrence
import app.velor.core.designsystem.resources.ic_trash
import app.velor.core.designsystem.resources.money_hidden
import app.velor.core.ui.resources.cancel
import app.velor.core.designsystem.util.dayMonthYearText
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.ui.resources.Res as UiRes

private const val SKELETON_ROWS = 3
private const val SKELETON_ACTIONS = 3
private val amountWidth = 200.dp
private val statusWidth = 84.dp

@Composable
internal fun TransactionDetailScreen(
    uiState: TransactionDetailUiState,
    uiEvent: Flow<TransactionDetailUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<TransactionDetailIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    onBack: () -> Unit = {},
    docked: Boolean = false,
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
    val entry = uiState.entry?.takeIf { uiState.status == DetailStatus.Ready }
    AdaptiveSheet(
        title = entry?.displayTitle() ?: stringResource(Res.string.detail_title),
        subtitle = entry?.categoryName,
        leading = when {
            entry != null -> {
                { EntryMark(entry) }
            }
            uiState.status == DetailStatus.Loading -> {
                { SkeletonSquare(size = VelorTheme.sizing.controlSm, cornerRadius = VelorTheme.radius.medium) }
            }
            else -> null
        },
        onDismiss = { if (!uiState.busy) onBack() },
        dismissEnabled = !uiState.busy,
        docked = docked,
    ) {
        when (uiState.status) {
            DetailStatus.Loading -> Skeleton(
                loading = true,
                placeholder = { DetailSkeleton() },
                content = {},
            )
            DetailStatus.NotFound -> EmptyState(title = stringResource(Res.string.detail_not_found))
            DetailStatus.Error -> ErrorState(
                title = stringResource(Res.string.ledger_error_title),
                text = stringResource(Res.string.ledger_error_text),
                onRetry = { onExecuteIntent(TransactionDetailIntent.Retry) },
            )
            DetailStatus.Ready -> entry?.let {
                DetailContent(
                    entry = it,
                    tags = uiState.tags,
                    transfer = uiState.transfer,
                    canChangeSeries = uiState.canChangeSeries,
                    canStop = uiState.impact?.canStop == true,
                    outcome = uiState.outcome,
                    paidByHand = uiState.paidByHand,
                    offStatement = uiState.offStatement,
                    busy = uiState.busy,
                    onExecuteIntent = onExecuteIntent,
                )
            }
        }
    }
    val sheet = uiState.sheet
    val impact = uiState.impact
    if (uiState.confirmDeleteAll && impact != null) {
        ConfirmDialog(
            title = stringResource(Res.string.series_delete_all_title),
            text = deleteAllText(impact, uiState.entry?.currencyCode ?: DEFAULT_CURRENCY_CODE),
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
    OverduePaymentDialog(
        entry = uiState.overduePayment,
        today = uiState.today,
        onConfirm = { onExecuteIntent(TransactionDetailIntent.ConfirmOverduePayment(it)) },
        onDismiss = { onExecuteIntent(TransactionDetailIntent.DismissOverduePayment) },
    )
}

@Composable
private fun DetailSkeleton() {
    val buttonShape = RoundedCornerShape(VelorTheme.radius.large)
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SkeletonBox(width = amountWidth, height = VelorTheme.spacing.xl)
            SkeletonBox(width = statusWidth, height = VelorTheme.spacing.lg)
        }
        Column {
            Divider()
            repeat(SKELETON_ROWS) { InfoRowSkeleton(index = it) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            SkeletonBox(height = VelorTheme.sizing.controlMd, shape = buttonShape)
            Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                repeat(SKELETON_ACTIONS) {
                    SkeletonBox(
                        modifier = Modifier.weight(1f),
                        height = VelorTheme.sizing.controlMd,
                        shape = buttonShape,
                    )
                }
            }
        }
    }
}

@Composable
private fun deleteAllText(impact: SeriesImpact, currencyCode: String): String {
    val parts = mutableListOf(
        pluralStringResource(Res.plurals.series_delete_all_count, impact.seriesCount, impact.seriesCount),
    )
    if (impact.seriesSettled > 0) {
        parts += pluralStringResource(Res.plurals.series_delete_all_paid, impact.seriesSettled, impact.seriesSettled)
    }
    val hidden = LocalPrivacy.current
    val hiddenText = stringResource(DesignSystemRes.string.money_hidden).lowercase()
    fun money(cents: Long) = if (hidden) hiddenText else formatMoney(cents, currencyCode, showPlus = true)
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
    tags: List<Tag>,
    transfer: TransferAmounts?,
    canChangeSeries: Boolean,
    canStop: Boolean,
    outcome: EntryOutcome?,
    paidByHand: Boolean,
    offStatement: Boolean,
    busy: Boolean,
    onExecuteIntent: (Intent<TransactionDetailIntentReceiver>) -> Unit,
) {
    val colors = VelorTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
        if (entry.unsent) {
            UnsentNote(
                actionLabel = stringResource(Res.string.detail_see_sync),
                onAction = { onExecuteIntent(TransactionDetailIntent.OpenSync) },
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (transfer != null) {
                    TransferAmountsLines(entry = entry, transfer = transfer)
                } else {
                    MoneyText(
                        cents = entry.amountCents,
                        currencyCode = entry.currencyCode,
                        type = entry.amountType(),
                        variant = TextVariant.AmountLarge,
                        showSign = entry.signed,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                ) {
                    entry.detailStatuses().forEach {
                        StatusBadge(status = it, pill = true, statementMonth = entry.statementMonth)
                    }
                }
            }
            val awaitedDate = outcome?.awaitedStatementDate
            val statementNote = when {
                entry.status == LedgerEntryStatus.OnInvoice -> stringResource(Res.string.detail_on_statement_note)
                awaitedDate != null ->
                    stringResource(Res.string.detail_awaits_statement_note, dayMonthText(awaitedDate))
                offStatement -> stringResource(Res.string.detail_off_statement_note)
                else -> null
            }
            if (statementNote != null) {
                Text(text = statementNote, variant = TextVariant.BodySmall, color = colors.muted)
            }
        }
        Column {
            Divider()
            InfoRow(
                label = stringResource(Res.string.detail_date),
                showLabel = false,
                value = entry.date.fullLabel(),
                icon = DesignSystemRes.drawable.ic_calendar,
            )
            if (entry.kind == LedgerEntryKind.Transfer) {
                AccountInfoRow(
                    label = stringResource(Res.string.detail_account_from),
                    name = entry.accountName,
                    sigla = entry.accountSigla,
                    logoUrl = entry.accountLogoUrl,
                )
                entry.counterAccountName?.let {
                    AccountInfoRow(
                        label = stringResource(Res.string.detail_account_to),
                        name = it,
                        sigla = entry.counterAccountSigla,
                        logoUrl = entry.counterAccountLogoUrl,
                    )
                }
            } else {
                AccountInfoRow(
                    label = stringResource(Res.string.detail_account),
                    showLabel = false,
                    name = entry.accountName,
                    sigla = entry.accountSigla,
                    logoUrl = entry.accountLogoUrl,
                )
            }
            val current = entry.installmentNumber
            val total = entry.installmentCount
            val repetition = when {
                current != null && total != null -> stringResource(
                    if (paidByHand) {
                        Res.string.detail_installment_manual
                    } else {
                        Res.string.tx_series_title_installment
                    },
                    current,
                    total,
                )
                entry.yearly -> stringResource(Res.string.tx_series_title_yearly)
                entry.monthly -> stringResource(Res.string.tx_series_title_monthly)
                else -> null
            }
            repetition?.let {
                InfoRow(
                    label = stringResource(Res.string.detail_repetition),
                    showLabel = false,
                    value = it,
                    icon = DesignSystemRes.drawable.ic_recurrence,
                    extra = if (current != null && total != null) {
                        { InstallmentMarks(current = current, total = total) }
                    } else {
                        null
                    },
                )
            }
            if (tags.isNotEmpty()) TagsInfoRow(tags = tags, onExecuteIntent = onExecuteIntent)
        }
        Actions(
            entry = entry,
            canChangeSeries = canChangeSeries,
            canStop = canStop,
            outcome = outcome,
            offStatement = offStatement,
            busy = busy,
            onExecuteIntent = onExecuteIntent,
        )
    }
}

@Composable
private fun TagsInfoRow(tags: List<Tag>, onExecuteIntent: (Intent<TransactionDetailIntentReceiver>) -> Unit) {
    InfoRow(label = stringResource(Res.string.tx_tags), icon = DesignSystemRes.drawable.ic_hash) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            tags.forEach { tag ->
                ActionChip(text = tag.name, description = stringResource(Res.string.tx_tags_open, tag.name)) {
                    onExecuteIntent(TransactionDetailIntent.OpenTag(tag.id))
                }
            }
        }
    }
}

@Composable
private fun TransferAmountsLines(entry: LedgerEntry, transfer: TransferAmounts) {
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        TransferAmountLine(
            label = stringResource(Res.string.detail_transfer_sent),
            cents = transfer.sentCents,
            currencyCode = transfer.sentCurrency,
            type = entry.amountType(),
        )
        TransferAmountLine(
            label = stringResource(Res.string.detail_transfer_received),
            cents = transfer.receivedCents,
            currencyCode = transfer.receivedCurrency,
            type = entry.amountType(),
        )
    }
}

@Composable
private fun TransferAmountLine(label: String, cents: Long, currencyCode: String, type: MoneyType) {
    Column {
        Text(text = label, variant = TextVariant.Caption, color = VelorTheme.colors.muted)
        MoneyText(cents = cents, currencyCode = currencyCode, type = type, variant = TextVariant.AmountLarge)
    }
}

@Composable
private fun AccountInfoRow(
    label: String,
    name: String,
    sigla: String,
    logoUrl: String?,
    showLabel: Boolean = true,
) {
    InfoRow(
        label = label,
        showLabel = showLabel,
        value = name,
        leading = { Sigla(text = sigla, size = SiglaSize.Regular, imageUrl = logoUrl) },
    )
}

@Composable
private fun Actions(
    entry: LedgerEntry,
    canChangeSeries: Boolean,
    canStop: Boolean,
    outcome: EntryOutcome?,
    offStatement: Boolean,
    busy: Boolean,
    onExecuteIntent: (Intent<TransactionDetailIntentReceiver>) -> Unit,
) {
    val settled = outcome?.state == EntryState.PAID
    val onInvoice = outcome?.state == EntryState.ON_STATEMENT
    val payable = outcome?.canPay == true
    val adjustment = entry.kind == LedgerEntryKind.Adjustment
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        if (!adjustment && (settled || onInvoice || payable)) {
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
                icon = when {
                    onInvoice -> DesignSystemRes.drawable.ic_invoice
                    settled -> DesignSystemRes.drawable.ic_clock
                    else -> DesignSystemRes.drawable.ic_check
                },
                enabled = !busy,
                onClick = { onExecuteIntent(TransactionDetailIntent.TogglePaid) },
            )
        }
        if (offStatement) {
            Button(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(Res.string.detail_return_to_statement),
                variant = ButtonVariant.Tonal,
                icon = DesignSystemRes.drawable.ic_invoice,
                enabled = !busy,
                onClick = { onExecuteIntent(TransactionDetailIntent.ReturnToStatement) },
            )
        }
        val inSeries = entry.seriesId != null
        val canEdit = entry.simple || adjustment || canChangeSeries
        if (entry.simple || inSeries || adjustment) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
            ) {
                if (canEdit) {
                    Button(
                        modifier = Modifier.weight(1f),
                        text = stringResource(Res.string.detail_edit),
                        variant = ButtonVariant.Tonal,
                        size = ButtonSize.Compact,
                        icon = DesignSystemRes.drawable.ic_edit,
                        enabled = !busy,
                        onClick = { onExecuteIntent(TransactionDetailIntent.Edit) },
                    )
                }
                if (!adjustment) {
                    Button(
                        modifier = Modifier.weight(1f),
                        text = stringResource(Res.string.detail_duplicate),
                        variant = ButtonVariant.Tonal,
                        size = ButtonSize.Compact,
                        icon = DesignSystemRes.drawable.ic_duplicate,
                        enabled = !busy,
                        onClick = { onExecuteIntent(TransactionDetailIntent.Duplicate) },
                    )
                }
                if (canEdit) {
                    Button(
                        modifier = Modifier.weight(1f),
                        text = stringResource(Res.string.detail_delete),
                        variant = ButtonVariant.OutlinedDestructive,
                        size = ButtonSize.Compact,
                        icon = DesignSystemRes.drawable.ic_trash,
                        enabled = !busy,
                        onClick = { onExecuteIntent(TransactionDetailIntent.Delete) },
                    )
                }
            }
        }
        if (inSeries && canStop && entry.monthly) {
            Button(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(Res.string.detail_stop_repeating),
                variant = ButtonVariant.Tonal,
                icon = DesignSystemRes.drawable.ic_recurrence,
                enabled = !busy,
                onClick = { onExecuteIntent(TransactionDetailIntent.StopRepeating) },
            )
        }
    }
}

@Composable
private fun EntryMark(entry: LedgerEntry) {
    val icon = entry.icon
    if (icon != null) {
        CategoryBadge(icon = icon, size = SiglaSize.Regular)
    } else {
        Sigla(text = entry.sigla, size = SiglaSize.Regular)
    }
}

@Composable
private fun LocalDate.fullLabel(): String = "${shortWeekdayName(dayOfWeek)}, ${dayMonthYearText(this)}"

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
                outcome = EntryOutcome(
                    state = EntryState.PENDING, countsLater = false, due = EntryDue.UPCOMING, dueToday = false,
                    canPay = true,
                ),
            ),
        )
    }
}

@Composable
@PreviewLightDark
private fun LoadingPreview() {
    VelorTheme {
        TransactionDetailScreen(uiState = TransactionDetailUiState())
    }
}
