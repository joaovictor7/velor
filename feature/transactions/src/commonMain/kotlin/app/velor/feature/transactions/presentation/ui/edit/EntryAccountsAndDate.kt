package app.velor.feature.transactions.presentation.ui.edit

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.chip.Chip
import app.velor.core.designsystem.component.category.drawable
import app.velor.core.designsystem.component.field.SelectField
import app.velor.core.designsystem.component.field.StepperField
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.transfer.TransferCard
import app.velor.core.designsystem.component.transfer.TransferSide
import app.velor.core.designsystem.resources.ic_exchange_medium
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.AccountOption
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryField
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryPicker
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntentReceiver
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditUiState
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransferSideView
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.tx_account
import app.velor.feature.transactions.resources.tx_account_error
import app.velor.feature.transactions.resources.tx_account_from_error
import app.velor.feature.transactions.resources.tx_account_missing_error
import app.velor.feature.transactions.resources.tx_account_swap
import app.velor.feature.transactions.resources.tx_category_choose
import app.velor.feature.transactions.resources.tx_counter_error
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.util.dayMonthYearText
import app.velor.feature.transactions.resources.tx_date
import app.velor.feature.transactions.resources.tx_date_before_account
import app.velor.feature.transactions.resources.tx_date_next
import app.velor.feature.transactions.resources.tx_date_previous
import app.velor.feature.transactions.resources.tx_date_tomorrow
import app.velor.feature.transactions.resources.tx_date_today
import app.velor.feature.transactions.resources.tx_date_yesterday
import app.velor.feature.transactions.resources.tx_transfer_pending_note
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.util.dayShortMonthLabel
import app.velor.core.designsystem.resources.Res as DesignSystemRes

private val pairFieldText = VelorTheme.sizing.controlLg
private val pairFieldChrome = VelorTheme.spacing.xs * 3 + VelorTheme.spacing.sm +
    VelorTheme.sizing.controlXs + VelorTheme.sizing.iconSm
private const val DATE_FIELD_WEIGHT = 1.3f

@Composable
internal fun SwapChip(
    uiState: TransactionEditUiState,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    if (form.type != TransactionType.TRANSFER || form.accountId == null || form.counterAccountId == null) return
    val swapLabel = stringResource(Res.string.tx_account_swap)
    val swap = { onExecuteIntent(TransactionEditIntent.SwapAccounts) }
    Chip(
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = swapLabel
            role = Role.Button
            onClick {
                swap()
                true
            }
        },
        text = swapLabel,
        selected = false,
        leadingIcon = DesignSystemRes.drawable.ic_exchange_medium,
        onClick = swap,
    )
}

@Composable
internal fun AccountsAndDate(
    uiState: TransactionEditUiState,
    errorScroll: Map<EntryField, BringIntoViewRequester>,
    showKeypad: Boolean,
    counterOnTop: Boolean,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    val transfer = form.type == TransactionType.TRANSFER
    val accountError = if (uiState.accountError) {
        stringResource(
            when {
                form.accountId != null -> Res.string.tx_account_error
                transfer -> Res.string.tx_account_from_error
                else -> Res.string.tx_account_missing_error
            },
        )
    } else {
        null
    }
    val counterError = if (uiState.counterError) stringResource(Res.string.tx_counter_error) else null
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val fontScale = LocalDensity.current.fontScale
        val pairMinWidth = (pairFieldChrome + pairFieldText * fontScale.coerceAtLeast(1f)) * (1 + DATE_FIELD_WEIGHT) +
            VelorTheme.spacing.xs
        val stacked = fontScale >= STACK_FONT_SCALE || maxWidth < pairMinWidth
        val date: @Composable (Modifier) -> Unit = { modifier ->
            StepperField(
                modifier = modifier,
                label = stringResource(Res.string.tx_date),
                value = dateLabel(form.date, uiState.today),
                previousDescription = stringResource(Res.string.tx_date_previous),
                nextDescription = stringResource(Res.string.tx_date_next),
                onPrevious = if (uiState.canStepToPreviousDay) {
                    { onExecuteIntent(TransactionEditIntent.StepDate(forward = false)) }
                } else {
                    null
                },
                onNext = if (uiState.canStepToNextDay) {
                    { onExecuteIntent(TransactionEditIntent.StepDate(forward = true)) }
                } else {
                    null
                },
                enabled = !uiState.saving,
                onClick = { onExecuteIntent(TransactionEditIntent.SetDatePickerVisible(true)) },
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            if (transfer) {
                val view = uiState.transferView
                val note = stringResource(Res.string.tx_transfer_pending_note)
                TransferCard(
                    modifier = Modifier
                        .bringIntoViewRequester(errorScroll.getValue(EntryField.Account))
                        .bringIntoViewRequester(errorScroll.getValue(EntryField.Counter)),
                    from = (view?.from ?: TransferSideView(null)).toTransferSide(uiState, accountError),
                    to = (view?.to ?: TransferSideView(null)).toTransferSide(uiState, counterError),
                    pendingNote = note.takeIf { view?.pendingNote == true },
                    onFromClick = { onExecuteIntent(TransactionEditIntent.SetPicker(EntryPicker.From)) },
                    onToClick = { onExecuteIntent(TransactionEditIntent.SetPicker(EntryPicker.To)) },
                )
                if (uiState.crossCurrency && !counterOnTop) {
                    CounterAmountField(
                        uiState = uiState,
                        requester = errorScroll.getValue(EntryField.CounterAmount),
                        showKeypad = showKeypad,
                        onExecuteIntent = onExecuteIntent,
                    )
                }
                date(Modifier.fillMaxWidth())
            } else {
                val account: @Composable (Modifier) -> Unit = { modifier ->
                    AccountSelect(
                        modifier = modifier.bringIntoViewRequester(errorScroll.getValue(EntryField.Account)),
                        label = Res.string.tx_account,
                        account = uiState.account(form.accountId),
                        logoUrl = uiState.logoUrl(uiState.account(form.accountId)),
                        error = accountError,
                        enabled = !uiState.isAdjustment,
                        onClick = { onExecuteIntent(TransactionEditIntent.SetPicker(EntryPicker.Account)) },
                    )
                }
                if (uiState.series?.thisOnly == false) {
                    account(Modifier.fillMaxWidth())
                } else {
                    FieldPair(stacked = stacked, first = account, second = date)
                }
            }
            uiState.dateBeforeAccountOpening?.let { opened ->
                Text(
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    text = stringResource(Res.string.tx_date_before_account, dayMonthYearText(opened)),
                    variant = TextVariant.BodySmall,
                    color = VelorTheme.colors.muted,
                )
            }
        }
    }
}

@Composable
private fun FieldPair(
    stacked: Boolean,
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit,
) {
    if (stacked) {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            first(Modifier.fillMaxWidth())
            second(Modifier.fillMaxWidth())
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            first(Modifier.weight(1f))
            second(Modifier.weight(DATE_FIELD_WEIGHT))
        }
    }
}

@Composable
private fun AccountSelect(
    modifier: Modifier,
    label: StringResource,
    account: AccountOption?,
    logoUrl: String?,
    error: String?,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    SelectField(
        modifier = modifier,
        label = stringResource(label),
        value = account?.name ?: stringResource(Res.string.tx_category_choose),
        leading = if (account != null) {
            { Sigla(text = account.sigla, size = SiglaSize.Small, imageUrl = logoUrl) }
        } else {
            null
        },
        error = error,
        enabled = enabled,
        onClick = onClick,
    )
}

@Composable
internal fun dateLabel(date: LocalDate?, today: LocalDate?): String = when {
    date == null -> stringResource(Res.string.tx_category_choose)
    date == today -> stringResource(Res.string.tx_date_today)
    date == today?.minus(1, DateTimeUnit.DAY) -> stringResource(Res.string.tx_date_yesterday)
    date == today?.plus(1, DateTimeUnit.DAY) -> stringResource(Res.string.tx_date_tomorrow)
    else -> {
        val dayAndMonth = dayShortMonthLabel(date)
        if (today == null || date.year != today.year) "$dayAndMonth ${date.year}" else dayAndMonth
    }
}

private fun TransferSideView.toTransferSide(uiState: TransactionEditUiState, error: String?) = TransferSide(
    name = account?.name,
    sigla = account?.sigla.orEmpty(),
    logoUrl = uiState.logoUrl(account),
    balanceCents = balanceCents,
    balanceAfterCents = balanceAfterCents,
    error = error,
    currencyCode = account?.currency ?: FinanceLimits.DEFAULT_CURRENCY,
)

@Composable
internal fun AccountOption.tinyMark(uiState: TransactionEditUiState) {
    Sigla(text = sigla, size = SiglaSize.Tiny, imageUrl = uiState.logoUrl(this))
}
