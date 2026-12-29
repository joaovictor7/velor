package app.velor.feature.transactions.presentation.ui.edit

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import app.velor.core.designsystem.component.field.SelectField
import app.velor.core.designsystem.component.field.StepperField
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.transfer.TransferCard
import app.velor.core.designsystem.component.transfer.TransferSide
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
import app.velor.core.designsystem.util.dayMonthText
import app.velor.core.designsystem.util.shortWeekdayName

@Composable
internal fun AccountsAndDate(
    uiState: TransactionEditUiState,
    errorScroll: Map<EntryField, BringIntoViewRequester>,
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
    Column(verticalArrangement = Arrangement.spacedBy(if (transfer) VelorTheme.spacing.xs else VelorTheme.spacing.md)) {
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
            if (uiState.crossCurrency) {
                CounterAmountField(
                    uiState = uiState,
                    requester = errorScroll.getValue(EntryField.CounterAmount),
                    onExecuteIntent = onExecuteIntent,
                )
            }
        } else {
            AccountSelect(
                modifier = Modifier.bringIntoViewRequester(errorScroll.getValue(EntryField.Account)),
                label = Res.string.tx_account,
                account = uiState.account(uiState.shownForm.accountId),
                logoUrl = uiState.logoUrl(uiState.account(uiState.shownForm.accountId)),
                error = accountError,
                enabled = !uiState.isAdjustment && !uiState.protectedLocked,
                onClick = { onExecuteIntent(TransactionEditIntent.SetPicker(EntryPicker.Account)) },
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            if (!transfer && uiState.offersDayOfMonth) {
                DayField(uiState = uiState, onExecuteIntent = onExecuteIntent)
            } else {
                DateField(uiState = uiState, onExecuteIntent = onExecuteIntent)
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
private fun DateField(
    uiState: TransactionEditUiState,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    StepperField(
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(Res.string.tx_date),
        value = dateLabel(uiState.form.date, uiState.today),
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
        val dayAndMonth = if (date.year == today?.year) dayMonthText(date) else dayMonthYearText(date)
        "${shortWeekdayName(date.dayOfWeek)}, $dayAndMonth"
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
internal fun AccountOption.TinyMark(uiState: TransactionEditUiState) {
    Sigla(text = sigla, size = SiglaSize.Tiny, imageUrl = uiState.logoUrl(this))
}
