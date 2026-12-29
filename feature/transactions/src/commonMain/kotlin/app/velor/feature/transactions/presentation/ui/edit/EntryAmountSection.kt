package app.velor.feature.transactions.presentation.ui.edit

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import app.velor.core.designsystem.component.amount.AmountField
import app.velor.core.designsystem.component.currency.currencyName
import app.velor.core.designsystem.component.field.FieldError
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntentReceiver
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditUiState
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.tx_amount_error
import app.velor.feature.transactions.resources.tx_counter_amount_error
import app.velor.feature.transactions.resources.tx_counter_amount_label
import app.velor.feature.transactions.resources.tx_currency_changed
import app.velor.feature.transactions.resources.tx_type_expense
import app.velor.feature.transactions.resources.tx_type_income
import app.velor.feature.transactions.resources.tx_type_transfer
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import app.velor.core.designsystem.component.amount.AmountTextField
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryField
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.ErrorFocus
import app.velor.feature.transactions.resources.tx_amount

@Composable
internal fun AmountSection(
    uiState: TransactionEditUiState,
    requester: BringIntoViewRequester,
    focusRequester: FocusRequester,
    descriptionFocus: FocusRequester,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    var focusedOnOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!focusedOnOpen) {
            focusedOnOpen = true
            if (uiState.isNew && uiState.form.amount.magnitudeCents == 0L) focusRequester.requestFocus()
        }
    }
    FocusOnNewError(
        errorFocus = uiState.errorFocus,
        applies = uiState.errorFocus?.field == EntryField.Amount && uiState.amountError,
        focusRequester = focusRequester,
    )
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        AmountTextField(
            modifier = Modifier.focusRequester(focusRequester),
            label = stringResource(Res.string.tx_amount),
            amount = uiState.shownForm.amount,
            flow = uiState.amountFlow(),
            currencyCode = uiState.currency,
            enabled = !uiState.saving && !uiState.protectedLocked,
            onKeyboardAction = { descriptionFocus.requestFocus() },
            onAmountChange = { onExecuteIntent(TransactionEditIntent.SetAmount(it)) },
        )
        uiState.currencyNotice?.let { code ->
            Text(
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                text = stringResource(Res.string.tx_currency_changed, currencyName(code).inSentence(code)),
                variant = TextVariant.BodySmall,
                color = VelorTheme.colors.muted,
            )
        }
        if (uiState.amountError) {
            FieldError(
                modifier = Modifier.bringIntoViewRequester(requester),
                text = stringResource(Res.string.tx_amount_error),
            )
        }
    }
}

@Composable
internal fun CounterAmountField(
    uiState: TransactionEditUiState,
    requester: BringIntoViewRequester,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val name = uiState.account(uiState.form.counterAccountId)?.name.orEmpty()
    val focusRequester = remember { FocusRequester() }
    FocusOnNewError(
        errorFocus = uiState.errorFocus,
        applies = uiState.errorFocus?.field == EntryField.CounterAmount && uiState.counterAmountError,
        focusRequester = focusRequester,
    )
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        AmountField(
            modifier = Modifier.focusRequester(focusRequester),
            label = stringResource(Res.string.tx_counter_amount_label, name),
            amount = uiState.form.counterAmount,
            currencyCode = uiState.counterCurrency,
            enabled = !uiState.saving,
            onAmountChange = { onExecuteIntent(TransactionEditIntent.SetCounterAmount(it)) },
        )
        if (uiState.counterAmountError) {
            FieldError(
                modifier = Modifier.bringIntoViewRequester(requester),
                text = stringResource(Res.string.tx_counter_amount_error, name),
            )
        }
    }
}

@Composable
private fun FocusOnNewError(errorFocus: ErrorFocus?, applies: Boolean, focusRequester: FocusRequester) {
    var focusedAttempt by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(errorFocus) {
        if (errorFocus == null) {
            focusedAttempt = 0
        } else if (applies && errorFocus.attempt != focusedAttempt) {
            focusedAttempt = errorFocus.attempt
            focusRequester.requestFocus()
        }
    }
}

internal fun TransactionEditUiState.amountFlow() = if (showsSignedAmount) null else form.type.flowType()

internal fun TransactionType.flowType() = when (this) {
    TransactionType.INCOME -> FlowType.Income
    TransactionType.TRANSFER -> FlowType.Transfer
    else -> FlowType.Expense
}

internal fun TransactionType.label(): StringResource = when (this) {
    TransactionType.INCOME -> Res.string.tx_type_income
    TransactionType.TRANSFER -> Res.string.tx_type_transfer
    else -> Res.string.tx_type_expense
}
