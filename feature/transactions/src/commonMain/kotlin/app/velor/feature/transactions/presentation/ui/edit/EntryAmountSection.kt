package app.velor.feature.transactions.presentation.ui.edit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import app.velor.core.designsystem.extension.keepOpenOnTouch
import app.velor.core.designsystem.component.amount.AmountDisplay
import app.velor.core.designsystem.component.amount.AmountField
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.currency.currencyName
import app.velor.core.designsystem.component.field.FieldError
import app.velor.core.designsystem.component.flow.color
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.resources.field_value_description
import app.velor.core.designsystem.resources.money_hidden
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntentReceiver
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditUiState
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.tx_amount_edit
import app.velor.feature.transactions.resources.tx_amount_error
import app.velor.feature.transactions.resources.tx_counter_amount_error
import app.velor.feature.transactions.resources.tx_counter_amount_label
import app.velor.feature.transactions.resources.tx_currency_changed
import app.velor.feature.transactions.resources.tx_type_expense
import app.velor.feature.transactions.resources.tx_type_income
import app.velor.feature.transactions.resources.tx_type_transfer
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes

@Composable
internal fun AmountSection(
    uiState: TransactionEditUiState,
    requester: BringIntoViewRequester,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
    counterField: (@Composable () -> Unit)? = null,
) {
    val focusManager = LocalFocusManager.current
    val form = uiState.form
    val flow = uiState.amountFlow()
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        if (uiState.keypadVisible && uiState.counterAmountActive) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = stringResource(Res.string.tx_amount_edit), role = Role.Button) {
                        onExecuteIntent(TransactionEditIntent.SetCounterAmountTargeted(false))
                    },
            ) {
                EntryAmountDisplay(uiState = uiState, flow = flow, active = false)
            }
            counterField?.invoke()
        } else if (uiState.keypadVisible) {
            AmountDisplay(amount = form.amount, flow = flow, currencyCode = uiState.currency)
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = stringResource(Res.string.tx_amount_edit), role = Role.Button) {
                        focusManager.clearFocus()
                        onExecuteIntent(TransactionEditIntent.SetKeypadVisible(true))
                    },
            ) {
                EntryAmountDisplay(uiState = uiState, flow = flow)
            }
        }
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
private fun EntryAmountDisplay(uiState: TransactionEditUiState, flow: FlowType?, active: Boolean = true) {
    val masked = LocalPrivacy.current && uiState.form.amount.prefilled
    val hidden = stringResource(DesignSystemRes.string.money_hidden)
    val spoken = if (flow == null) {
        hidden
    } else {
        val type = stringResource(uiState.form.type.label())
        stringResource(DesignSystemRes.string.field_value_description, type, hidden)
    }
    Box(modifier = if (masked) Modifier.clearAndSetSemantics { contentDescription = spoken } else Modifier) {
        AmountDisplay(
            amount = uiState.form.amount,
            flow = flow,
            currencyCode = uiState.currency,
            active = active,
        )
    }
}

@Composable
internal fun CounterAmountField(
    uiState: TransactionEditUiState,
    requester: BringIntoViewRequester,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
    showKeypad: Boolean = true,
    scrollIntoView: Boolean = true,
) {
    val focusManager = LocalFocusManager.current
    val name = uiState.account(uiState.form.counterAccountId)?.name.orEmpty()
    val fieldRequester = remember { BringIntoViewRequester() }
    var taps by remember { mutableIntStateOf(0) }
    LaunchedEffect(uiState.counterAmountActive, taps, showKeypad) {
        if (scrollIntoView && uiState.counterAmountActive && showKeypad) {
            withFrameNanos { }
            fieldRequester.bringIntoView()
        }
    }
    Column(
        modifier = Modifier.keepOpenOnTouch(showKeypad),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        AmountField(
            modifier = Modifier.bringIntoViewRequester(fieldRequester),
            label = stringResource(Res.string.tx_counter_amount_label, name),
            amount = uiState.form.counterAmount,
            currencyCode = uiState.counterCurrency,
            active = uiState.counterAmountActive,
            onClick = {
                focusManager.clearFocus()
                taps++
                onExecuteIntent(TransactionEditIntent.SetCounterAmountTargeted(true))
            },
        )
        if (uiState.counterAmountError) {
            FieldError(
                modifier = Modifier.bringIntoViewRequester(requester),
                text = stringResource(Res.string.tx_counter_amount_error, name),
            )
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
