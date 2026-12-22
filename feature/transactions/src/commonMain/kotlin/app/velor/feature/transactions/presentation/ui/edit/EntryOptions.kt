package app.velor.feature.transactions.presentation.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.velor.core.designsystem.component.chip.CheckChip
import app.velor.core.designsystem.component.chip.OptionChip
import app.velor.core.designsystem.component.list.SwitchRow
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.resources.ic_more
import app.velor.core.designsystem.resources.ic_out_of_calc
import app.velor.core.designsystem.resources.ic_recurrence
import app.velor.core.designsystem.resources.money_hidden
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
import app.velor.feature.transactions.resources.tx_installment_chip
import app.velor.feature.transactions.resources.tx_more
import app.velor.feature.transactions.resources.tx_more_options
import app.velor.feature.transactions.resources.tx_option_change
import app.velor.feature.transactions.resources.tx_out_of_calc
import app.velor.feature.transactions.resources.tx_out_of_calc_text
import app.velor.feature.transactions.resources.tx_repeat_installments
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EntryOptionsRow(
    uiState: TransactionEditUiState,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    val showSettled = uiState.offersSettledChoice || uiState.futureStaysPending
    val showMore = uiState.hasMoreOptions
    val showSwap = form.type == TransactionType.TRANSFER && form.accountId != null &&
        form.counterAccountId != null
    if (!showSettled && !showMore && !showSwap) return
    val focusManager = LocalFocusManager.current
    val open = {
        focusManager.clearFocus()
        onExecuteIntent(TransactionEditIntent.SetOptionsVisible(true))
    }
    val change = stringResource(Res.string.tx_option_change)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        if (showSettled) {
            CheckChip(
                text = uiState.settledText(),
                checked = uiState.offersSettledChoice && form.settled,
                enabled = uiState.offersSettledChoice && !uiState.saving,
                onCheckedChange = { onExecuteIntent(TransactionEditIntent.SetSettled(it)) },
            )
        }
        if (uiState.canRepeat && form.repeat != EntryRepeat.None) {
            RepeatChip(uiState = uiState, onClickLabel = change, onClick = open)
        }
        if (showMore && form.excludedFromTotals) {
            OptionChip(
                text = stringResource(Res.string.tx_out_of_calc),
                icon = DesignSystemRes.drawable.ic_out_of_calc,
                chosen = true,
                enabled = !uiState.saving,
                onClickLabel = change,
                onClick = open,
            )
        }
        if (showMore) {
            OptionChip(
                text = stringResource(Res.string.tx_more),
                icon = DesignSystemRes.drawable.ic_more,
                enabled = !uiState.saving,
                onClick = open,
            )
        }
        SwapChip(uiState = uiState, onExecuteIntent = onExecuteIntent)
    }
}

@Composable
private fun RepeatChip(uiState: TransactionEditUiState, onClickLabel: String, onClick: () -> Unit) {
    val form = uiState.form
    val plan = (uiState.installmentPlan as? FinanceResult.Success)?.value
    val masked = plan != null && LocalPrivacy.current && form.amount.prefilled
    val times = form.installmentCount + TIMES_SIGN
    val text = when {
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
    OptionChip(
        modifier = if (masked) Modifier.semantics { contentDescription = spoken } else Modifier,
        text = text,
        icon = DesignSystemRes.drawable.ic_recurrence,
        chosen = true,
        enabled = !uiState.saving,
        onClickLabel = onClickLabel,
        onClick = onClick,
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
        if (uiState.canRepeat) {
            RepeatSection(
                uiState = uiState,
                installmentsRequester = installmentsRequester,
                repeatRequester = repeatRequester,
                onExecuteIntent = onExecuteIntent,
            )
        }
        StatementRow(uiState = uiState, onExecuteIntent = onExecuteIntent)
        SwitchRow(
            title = stringResource(Res.string.tx_out_of_calc),
            subtitle = stringResource(Res.string.tx_out_of_calc_text),
            checked = uiState.form.excludedFromTotals,
            enabled = !uiState.saving,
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
