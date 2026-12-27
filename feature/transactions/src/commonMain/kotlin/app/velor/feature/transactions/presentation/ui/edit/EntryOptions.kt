package app.velor.feature.transactions.presentation.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonSize
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.chip.OptionChip
import app.velor.core.designsystem.component.field.CheckField
import app.velor.core.designsystem.component.field.SelectField
import app.velor.core.designsystem.component.list.SwitchRow
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.resources.ic_out_of_calc
import app.velor.core.designsystem.resources.ic_recurrence
import app.velor.core.designsystem.resources.money_hidden
import app.velor.core.designsystem.resources.ic_transfer
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.HIDDEN_AMOUNT
import app.velor.core.designsystem.util.formatMoney
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryField
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryRepeat
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntentReceiver
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditUiState
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.detail_repetition
import app.velor.feature.transactions.resources.tx_account_swap
import app.velor.feature.transactions.resources.tx_account_swap_short
import app.velor.feature.transactions.resources.tx_auto_settle_off
import app.velor.feature.transactions.resources.tx_auto_settle_on
import app.velor.feature.transactions.resources.tx_auto_settle_title
import app.velor.feature.transactions.resources.tx_installment_chip
import app.velor.feature.transactions.resources.tx_more_options
import app.velor.feature.transactions.resources.tx_option_change
import app.velor.feature.transactions.resources.tx_out_of_calc
import app.velor.feature.transactions.resources.tx_out_of_calc_text
import app.velor.feature.transactions.resources.tx_repeat_installments
import app.velor.feature.transactions.resources.tx_repeat_never
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes

private const val REPEAT_FIELD_WEIGHT = 1.3f

@Composable
internal fun EntryOptionsRow(
    uiState: TransactionEditUiState,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    val showSettled = uiState.offersSettledChoice
    val hasSecond = when {
        uiState.canRepeat -> true
        form.type == TransactionType.TRANSFER -> form.accountId != null && form.counterAccountId != null
        else -> uiState.series != null
    }
    if (!showSettled && !hasSecond) return
    val focusManager = LocalFocusManager.current
    val open = {
        focusManager.clearFocus()
        onExecuteIntent(TransactionEditIntent.SetOptionsVisible(true))
    }
    val settled: @Composable (Modifier) -> Unit = { modifier ->
        CheckField(
            modifier = modifier,
            text = uiState.settledText(),
            checked = form.settled,
            enabled = !uiState.saving,
            onCheckedChange = { onExecuteIntent(TransactionEditIntent.SetSettled(it)) },
        )
    }
    val second: @Composable (Modifier) -> Unit = { modifier ->
        SecondOptionField(
            modifier = modifier,
            uiState = uiState,
            onOpenOptions = open,
            onExecuteIntent = onExecuteIntent,
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        when {
            showSettled && hasSecond -> OptionFields(
                transfer = form.type == TransactionType.TRANSFER,
                first = settled,
                second = second,
            )
            showSettled -> settled(Modifier)
            else -> second(Modifier.fillMaxWidth())
        }
        if (uiState.canRepeat && form.excludedFromTotals) {
            OptionChip(
                text = stringResource(Res.string.tx_out_of_calc),
                icon = DesignSystemRes.drawable.ic_out_of_calc,
                enabled = !uiState.saving,
                onClickLabel = stringResource(Res.string.tx_option_change),
                onClick = open,
            )
        }
    }
}

/** Two fields that always share a row: their texts shrink, so nothing moves when a value changes. */
@Composable
internal fun OptionFields(
    transfer: Boolean,
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        first(Modifier.weight(1f))
        second(Modifier.weight(if (transfer) 1f else REPEAT_FIELD_WEIGHT))
    }
}

@Composable
private fun SecondOptionField(
    modifier: Modifier,
    uiState: TransactionEditUiState,
    onOpenOptions: () -> Unit,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    when {
        uiState.canRepeat -> RepeatField(modifier = modifier, uiState = uiState, onClick = onOpenOptions)
        uiState.form.type == TransactionType.TRANSFER -> SwapButton(
            modifier = modifier,
            enabled = !uiState.saving,
            onSwap = { onExecuteIntent(TransactionEditIntent.SwapAccounts) },
        )
        else -> CheckField(
            modifier = modifier,
            text = stringResource(Res.string.tx_out_of_calc),
            checked = uiState.form.excludedFromTotals,
            enabled = !uiState.saving,
            onCheckedChange = { onExecuteIntent(TransactionEditIntent.SetExcludedFromTotals(it)) },
        )
    }
}

@Composable
private fun RepeatField(modifier: Modifier, uiState: TransactionEditUiState, onClick: () -> Unit) {
    val form = uiState.form
    val plan = (uiState.installmentPlan as? FinanceResult.Success)?.value
    val masked = plan != null && LocalPrivacy.current && form.amount.prefilled
    val times = form.installmentCount + TIMES_SIGN
    val value = when {
        form.repeat == EntryRepeat.None -> stringResource(Res.string.tx_repeat_never)
        form.repeat != EntryRepeat.Installments -> stringResource(form.repeat.label())
        plan != null -> stringResource(
            Res.string.tx_installment_chip,
            times,
            if (masked) HIDDEN_AMOUNT else formatMoney(plan.parts.last(), uiState.currency),
        )
        form.installmentCount.isNotEmpty() -> times
        else -> stringResource(Res.string.tx_repeat_installments)
    }
    val hiddenLabel = stringResource(DesignSystemRes.string.money_hidden)
    val spoken = stringResource(Res.string.tx_installment_chip, times, hiddenLabel)
    SelectField(
        modifier = modifier,
        label = stringResource(Res.string.detail_repetition),
        value = value,
        spokenValue = if (masked) spoken else value,
        leading = {
            Icon(
                modifier = Modifier.size(VelorTheme.sizing.iconMd),
                painter = painterResource(DesignSystemRes.drawable.ic_recurrence),
                contentDescription = null,
                tint = VelorTheme.colors.ink,
            )
        },
        shrinkToFit = true,
        enabled = !uiState.saving,
        onClick = onClick,
    )
}

@Composable
private fun SwapButton(modifier: Modifier, enabled: Boolean, onSwap: () -> Unit) {
    Button(
        modifier = modifier,
        text = stringResource(Res.string.tx_account_swap_short),
        variant = ButtonVariant.Secondary,
        size = ButtonSize.Compact,
        enabled = enabled,
        icon = DesignSystemRes.drawable.ic_transfer,
        spokenText = stringResource(Res.string.tx_account_swap),
        onClick = onSwap,
    )
}

@Composable
internal fun EntryOptionsSheet(
    uiState: TransactionEditUiState,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val installmentsRequester = remember { BringIntoViewRequester() }
    val repeatRequester = remember { BringIntoViewRequester() }
    AdaptiveSheet(
        title = stringResource(Res.string.tx_more_options),
        onDismiss = { onExecuteIntent(TransactionEditIntent.SetOptionsVisible(false)) },
    ) {
        RepeatSection(
            uiState = uiState,
            installmentsRequester = installmentsRequester,
            repeatRequester = repeatRequester,
            onExecuteIntent = onExecuteIntent,
        )
        StatementRow(uiState = uiState, onExecuteIntent = onExecuteIntent)
        if (uiState.offersAutoSettleChoice) {
            val automatic = uiState.form.autoSettle
            SwitchRow(
                title = stringResource(Res.string.tx_auto_settle_title),
                subtitle = stringResource(
                    if (automatic) Res.string.tx_auto_settle_on else Res.string.tx_auto_settle_off,
                ),
                checked = automatic,
                enabled = !uiState.saving,
                onCheckedChange = { onExecuteIntent(TransactionEditIntent.SetAutoSettle(it)) },
            )
        }
        SwitchRow(
            title = stringResource(Res.string.tx_out_of_calc),
            subtitle = stringResource(Res.string.tx_out_of_calc_text),
            checked = uiState.form.excludedFromTotals,
            enabled = !uiState.saving,
            divider = false,
            onCheckedChange = { onExecuteIntent(TransactionEditIntent.SetExcludedFromTotals(it)) },
        )
        LaunchedEffect(uiState.errorFocus) {
            when (uiState.errorFocus?.field) {
                EntryField.Installments -> installmentsRequester.bringIntoView()
                EntryField.Repeat -> repeatRequester.bringIntoView()
                else -> Unit
            }
        }
    }
}
