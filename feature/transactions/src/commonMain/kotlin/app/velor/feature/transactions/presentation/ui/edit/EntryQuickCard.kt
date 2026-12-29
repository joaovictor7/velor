package app.velor.feature.transactions.presentation.ui.edit

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import app.velor.core.designsystem.component.ledger.LedgerRowContent
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.textfield.capitalizeFirst
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.domain.finance.model.TransactionType
import app.velor.feature.transactions.domain.quickentry.RepeatableEntry
import app.velor.feature.transactions.resources.tx_quick_repeat_action
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import app.velor.core.designsystem.component.parse.ParseCard
import app.velor.core.designsystem.component.parse.ParsePiece
import app.velor.core.designsystem.component.category.drawable
import app.velor.core.designsystem.component.flow.color
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.flow.icon
import app.velor.core.designsystem.resources.ic_calendar
import app.velor.core.designsystem.util.formatMoney
import app.velor.core.designsystem.resources.money_hidden
import app.velor.core.designsystem.util.HIDDEN_AMOUNT
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.transactions.domain.quickentry.QuickEntryWarning
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.QuickEntryMerge
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.QuickPiece
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntentReceiver
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditUiState
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.tx_quick_from
import app.velor.feature.transactions.resources.tx_quick_installments
import app.velor.feature.transactions.resources.tx_quick_installments_each
import app.velor.feature.transactions.resources.tx_quick_not_understood
import app.velor.feature.transactions.resources.tx_quick_to
import app.velor.feature.transactions.resources.tx_quick_warning_ambiguous_account
import app.velor.feature.transactions.resources.tx_quick_warning_ambiguous_amount
import app.velor.feature.transactions.resources.tx_quick_warning_ambiguous_category
import app.velor.feature.transactions.resources.tx_quick_warning_ambiguous_date
import app.velor.feature.transactions.resources.tx_quick_warning_ambiguous_type
import app.velor.feature.transactions.resources.tx_quick_warning_amount_too_large
import app.velor.feature.transactions.resources.tx_quick_warning_description_truncated
import app.velor.feature.transactions.resources.tx_quick_warning_installment_too_small
import app.velor.feature.transactions.resources.tx_quick_warning_installment_value_not_applied
import app.velor.feature.transactions.resources.tx_quick_warning_installment_value_unclear
import app.velor.feature.transactions.resources.tx_quick_warning_installments_only_expense
import app.velor.feature.transactions.resources.tx_quick_warning_installments_unclear
import app.velor.feature.transactions.resources.tx_quick_warning_invalid_date
import app.velor.feature.transactions.resources.tx_quick_warning_invalid_installments
import app.velor.feature.transactions.resources.tx_quick_warning_transfer_direction
import app.velor.feature.transactions.resources.tx_quick_warning_transfer_needs_two
import app.velor.feature.transactions.resources.tx_quick_warning_unrecognized_date
import app.velor.feature.transactions.resources.tx_quick_warning_unsupported_amount
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.parse_understood
import app.velor.core.designsystem.resources.Res as DesignSystemRes

@Composable
internal fun QuickEntryCard(
    uiState: TransactionEditUiState,
    preview: QuickEntryMerge,
    descriptionFocus: FocusRequester,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val expanded = LocalWindowWidthClass.current == WindowWidthClass.Expanded
    val requester = remember { BringIntoViewRequester() }
    val flow = preview.form.type.flowType()
    val currency = uiState.account(preview.form.accountId)?.currency ?: uiState.currency
    val pieces = preview.pieces.mapNotNull { it.toParsePiece(uiState, flow, currency) }
    val warnings = (uiState.quick.draft?.warnings.orEmpty() + preview.warnings).distinct()
        .map { stringResource(it.message()) }
    val notUnderstood = stringResource(Res.string.tx_quick_not_understood)
    val notes = if (preview.applicable) warnings else listOf(notUnderstood) + warnings
    LaunchedEffect(pieces.size, notes.size) { requester.bringIntoView() }
    ParseCard(
        modifier = Modifier.bringIntoViewRequester(requester),
        pieces = pieces,
        notes = notes,
        title = null,
        description = stringResource(DesignSystemRes.string.parse_understood).takeIf { preview.applicable },
        onApply = if (preview.applicable) {
            {
                if (expanded) descriptionFocus.requestFocus() else focusManager.clearFocus()
                onExecuteIntent(TransactionEditIntent.ApplyQuickEntry)
            }
        } else {
            null
        },
    )
}

@Composable
internal fun RepeatEntryCards(
    uiState: TransactionEditUiState,
    entries: List<RepeatableEntry>,
    descriptionFocus: FocusRequester,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val expanded = LocalWindowWidthClass.current == WindowWidthClass.Expanded
    val action = stringResource(Res.string.tx_quick_repeat_action)
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        entries.forEach { entry ->
            RepeatEntryCard(uiState = uiState, entry = entry, action = action) {
                if (expanded) descriptionFocus.requestFocus() else focusManager.clearFocus()
                onExecuteIntent(TransactionEditIntent.ApplyRepeat(entry))
            }
        }
    }
}

@Composable
private fun RepeatEntryCard(
    uiState: TransactionEditUiState,
    entry: RepeatableEntry,
    action: String,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    val transfer = entry.type == TransactionType.TRANSFER
    val income = entry.type == TransactionType.INCOME
    val date = dateLabel(entry.date, uiState.today)
    val destination = entry.counterAccountName.orEmpty()
    val spokenFrom = stringResource(Res.string.tx_quick_from, entry.accountName)
    val spokenTo = stringResource(Res.string.tx_quick_to, destination)
    val shown = listOfNotNull(
        entry.categoryName,
        if (transfer) "${entry.accountName} \u2192 $destination" else entry.accountName,
        date,
    ).joinToString(SEPARATOR)
    val spoken = listOfNotNull(
        entry.categoryName,
        if (transfer) "$spokenFrom $spokenTo" else entry.accountName,
        date,
    ).joinToString(SEPARATOR)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface, shape)
            .pointerInteraction(shape = shape)
            .border(VelorTheme.stroke.hairline, colors.line, shape)
            .clickable(role = Role.Button, onClickLabel = action, onClick = onClick)
            .padding(horizontal = VelorTheme.spacing.md, vertical = VelorTheme.spacing.sm),
    ) {
        LedgerRowContent(
            sigla = uiState.account(entry.accountId)?.sigla.orEmpty(),
            icon = uiState.categories.firstOrNull { it.id == entry.categoryId }?.icon,
            flow = FlowType.Transfer.takeIf { transfer },
            title = entry.description.capitalizeFirst(),
            supporting = {
                Text(
                    modifier = Modifier.semantics { contentDescription = spoken },
                    text = shown,
                    variant = TextVariant.Caption,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            amountCents = if (transfer || income) entry.amountCents else -entry.amountCents,
            currencyCode = entry.currency,
            amountType = if (income) MoneyType.Income else MoneyType.Neutral,
            showSign = !transfer,
        )
    }
}

private const val SEPARATOR = " \u00B7 "

@Composable
private fun QuickPiece.toParsePiece(
    uiState: TransactionEditUiState,
    flow: FlowType,
    currency: String,
): ParsePiece? = when (this) {
    is QuickPiece.Amount -> {
        val hiddenLabel = stringResource(DesignSystemRes.string.money_hidden)
        val value = formatMoney(cents, currency)
        if (installmentsEach == null) {
            ParsePiece(
                text = value,
                hiddenText = HIDDEN_AMOUNT,
                hiddenLabel = hiddenLabel,
                icon = flow.icon,
                color = flow.color(),
            )
        } else {
            ParsePiece(
                text = stringResource(Res.string.tx_quick_installments_each, installmentsEach, value),
                hiddenText = stringResource(Res.string.tx_quick_installments_each, installmentsEach, HIDDEN_AMOUNT),
                hiddenLabel = stringResource(Res.string.tx_quick_installments_each, installmentsEach, hiddenLabel),
                icon = flow.icon,
                color = flow.color(),
            )
        }
    }
    is QuickPiece.Installments -> ParsePiece(stringResource(Res.string.tx_quick_installments, count))
    is QuickPiece.Description -> ParsePiece(text)
    is QuickPiece.Category -> uiState.categories.firstOrNull { it.id == id }
        ?.let { ParsePiece(text = it.name, icon = it.icon.drawable()) }
    is QuickPiece.Account -> uiState.account(id)?.let {
        ParsePiece(
            text = if (transfer) stringResource(Res.string.tx_quick_from, it.name) else it.name,
            leadingContent = { it.TinyMark(uiState) },
        )
    }
    is QuickPiece.Counter -> uiState.account(id)?.let {
        ParsePiece(text = stringResource(Res.string.tx_quick_to, it.name), leadingContent = { it.TinyMark(uiState) })
    }
    is QuickPiece.Date -> ParsePiece(
        text = dateLabel(date, uiState.today),
        icon = DesignSystemRes.drawable.ic_calendar,
    )
    is QuickPiece.Type -> ParsePiece(
        text = stringResource(this.type.label()),
        icon = this.type.flowType().icon,
        color = this.type.flowType().color(),
    )
}

private fun QuickEntryWarning.message(): StringResource = when (this) {
    QuickEntryWarning.AmbiguousAmount -> Res.string.tx_quick_warning_ambiguous_amount
    QuickEntryWarning.AmountTooLarge -> Res.string.tx_quick_warning_amount_too_large
    QuickEntryWarning.InvalidInstallments -> Res.string.tx_quick_warning_invalid_installments
    QuickEntryWarning.InstallmentsOnlyForExpense -> Res.string.tx_quick_warning_installments_only_expense
    QuickEntryWarning.InstallmentAmountTooSmall -> Res.string.tx_quick_warning_installment_too_small
    QuickEntryWarning.InvalidDate -> Res.string.tx_quick_warning_invalid_date
    QuickEntryWarning.AmbiguousDate -> Res.string.tx_quick_warning_ambiguous_date
    QuickEntryWarning.AmbiguousAccount -> Res.string.tx_quick_warning_ambiguous_account
    QuickEntryWarning.TransferNeedsTwoAccounts -> Res.string.tx_quick_warning_transfer_needs_two
    QuickEntryWarning.TransferDirectionUnclear -> Res.string.tx_quick_warning_transfer_direction
    QuickEntryWarning.AmbiguousType -> Res.string.tx_quick_warning_ambiguous_type
    QuickEntryWarning.AmbiguousCategory -> Res.string.tx_quick_warning_ambiguous_category
    QuickEntryWarning.DescriptionTruncated -> Res.string.tx_quick_warning_description_truncated
    QuickEntryWarning.UnsupportedAmount -> Res.string.tx_quick_warning_unsupported_amount
    QuickEntryWarning.UnrecognizedDate -> Res.string.tx_quick_warning_unrecognized_date
    QuickEntryWarning.InstallmentsUnclear -> Res.string.tx_quick_warning_installments_unclear
    QuickEntryWarning.InstallmentValueNotApplied -> Res.string.tx_quick_warning_installment_value_not_applied
    QuickEntryWarning.InstallmentValueUnclear -> Res.string.tx_quick_warning_installment_value_unclear
}
