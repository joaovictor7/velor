package app.velor.feature.transactions.presentation.ui.edit

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.input.KeyboardType
import app.velor.core.designsystem.component.chip.Chip
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.field.Field
import app.velor.core.designsystem.component.field.FieldError
import app.velor.core.designsystem.component.list.SwitchRow
import app.velor.core.designsystem.component.segmented.SegmentedControl
import app.velor.core.designsystem.component.field.StepperField
import app.velor.core.designsystem.component.field.enums.StepperSymbols
import app.velor.core.designsystem.component.installment.InstallmentPurchaseSummary
import app.velor.core.designsystem.component.installment.InstallmentRangeMarks
import app.velor.core.designsystem.component.flow.color
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.designsystem.component.textfield.rememberSyncedTextFieldState
import app.velor.core.designsystem.component.textfield.digitsLimit
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.formatMoney
import app.velor.core.designsystem.resources.money_hidden
import app.velor.core.designsystem.util.HIDDEN_AMOUNT
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.util.fullMonthName
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.OccurrencePayment
import app.velor.core.domain.finance.rule.countingMonth
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryRepeat
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.InstallmentAmountMode
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.InstallmentPlan
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryPicker
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntentReceiver
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditUiState
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.tx_installment_count
import app.velor.feature.transactions.resources.tx_installment_less
import app.velor.feature.transactions.resources.tx_installment_more
import app.velor.feature.transactions.resources.tx_installment_error_count
import app.velor.feature.transactions.resources.tx_installment_error_small
import app.velor.feature.transactions.resources.tx_installment_mode_each
import app.velor.feature.transactions.resources.tx_installment_mode_total
import app.velor.feature.transactions.resources.tx_installment_preview_each
import app.velor.feature.transactions.resources.tx_installment_preview_split
import app.velor.feature.transactions.resources.tx_installment_preview_total
import app.velor.feature.transactions.resources.tx_monthly_info
import app.velor.feature.transactions.resources.tx_monthly_info_short
import app.velor.feature.transactions.resources.tx_monthly_overdue
import app.velor.feature.transactions.resources.tx_monthly_start_old
import app.velor.feature.transactions.resources.tx_on_statement_off
import app.velor.feature.transactions.resources.tx_on_statement_none
import app.velor.feature.transactions.resources.tx_on_statement_title
import app.velor.feature.transactions.resources.tx_repeat
import app.velor.feature.transactions.resources.tx_repeat_installments
import app.velor.feature.transactions.resources.tx_repeat_monthly
import app.velor.feature.transactions.resources.tx_repeat_none
import app.velor.feature.transactions.resources.series_edit_next_monthly_text
import app.velor.feature.transactions.resources.series_edit_only_this_text
import app.velor.feature.transactions.resources.tx_installment_becomes_first
import app.velor.feature.transactions.resources.tx_monthly_info_from_this
import app.velor.feature.transactions.resources.tx_monthly_info_short_from_this
import app.velor.feature.transactions.resources.tx_series_monthly_marks_spoken
import app.velor.feature.transactions.resources.tx_settled_on_statement
import app.velor.feature.transactions.resources.tx_series_day
import app.velor.feature.transactions.resources.tx_series_day_error
import app.velor.feature.transactions.resources.tx_series_day_hint
import app.velor.feature.transactions.resources.tx_series_day_short
import app.velor.feature.transactions.resources.tx_settled_expense
import app.velor.feature.transactions.resources.tx_settled_first_expense
import app.velor.feature.transactions.resources.tx_settled_first_income
import app.velor.feature.transactions.resources.tx_settled_first_installment
import app.velor.feature.transactions.resources.tx_settled_income
import app.velor.feature.transactions.resources.tx_settled_transfer
import kotlin.math.abs
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource
import app.velor.core.designsystem.util.dayMonthYearText
import app.velor.core.designsystem.util.monthInSentence
import app.velor.core.designsystem.util.monthNameWithYear
import app.velor.core.designsystem.resources.Res as DesignSystemRes

private val installmentStepperWidth = VelorTheme.sizing.controlSm * 2 + VelorTheme.sizing.controlMd
private const val PREVIEW_LIST_MAX = 4
private const val MONTHLY_MARK_FROM = 4
private const val MONTHLY_MARKS = 12
private const val DAY_MAX_DIGITS = 2
private const val MONTH_SHORTEST_DAYS = 28

internal fun String.inSentence(code: String) =
    if (this == code || getOrNull(1)?.isUpperCase() == true) this else replaceFirstChar { it.lowercase() }

@Composable
internal fun DayField(
    uiState: TransactionEditUiState,
    requester: BringIntoViewRequester,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    val dayState = rememberSyncedTextFieldState(form.dayOfMonth) {
        onExecuteIntent(TransactionEditIntent.SetDayOfMonth(it))
    }
    Field(
        label = stringResource(Res.string.tx_series_day),
        error = if (uiState.dayError) stringResource(Res.string.tx_series_day_error) else null,
    ) { fieldModifier ->
        TextField(
            modifier = fieldModifier.fillMaxWidth().bringIntoViewRequester(requester),
            state = dayState,
            placeholderText = stringResource(Res.string.tx_series_day_hint),
            isError = uiState.dayError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            inputTransformation = digitsLimit(DAY_MAX_DIGITS),
        )
    }
    if ((form.dayOfMonthValue ?: 0) > MONTH_SHORTEST_DAYS) {
        Text(
            text = stringResource(Res.string.tx_series_day_short),
            variant = TextVariant.BodySmall,
            color = VelorTheme.colors.muted,
        )
    }
}

@Composable
internal fun SeriesSummary(uiState: TransactionEditUiState) {
    val info = uiState.series ?: return
    val color = uiState.form.type.flowType().color()
    if (info.installment) {
        val count = info.count ?: return
        val totals = uiState.purchaseTotals ?: return
        InstallmentPurchaseSummary(
            highlighted = info.highlighted,
            total = count,
            totalCents = abs(totals.newCents),
            previousTotalCents = abs(totals.currentCents),
            currencyCode = uiState.currency,
            color = color,
        )
    } else {
        val text = stringResource(
            if (info.thisOnly) Res.string.series_edit_only_this_text else Res.string.series_edit_next_monthly_text,
        )
        val spoken = stringResource(Res.string.tx_series_monthly_marks_spoken, text)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics { contentDescription = spoken }
                .padding(vertical = VelorTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            InstallmentRangeMarks(
                highlighted = if (info.thisOnly) {
                    setOf(MONTHLY_MARK_FROM)
                } else {
                    (MONTHLY_MARK_FROM..MONTHLY_MARKS).toSet()
                },
                total = MONTHLY_MARKS,
                color = color,
            )
            Text(text = text, variant = TextVariant.Caption, color = VelorTheme.colors.muted)
        }
        Divider()
    }
}

@Composable
internal fun SettledRow(
    uiState: TransactionEditUiState,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    val date = form.date
    if (uiState.offersStatementChoice && date != null) {
        val onStatement = uiState.firstOnStatement
        val counting = countingMonth(date, onNextStatement = true)
        SwitchRow(
            title = stringResource(Res.string.tx_on_statement_title),
            subtitle = when {
                uiState.firstMonthHasNoStatement -> stringResource(
                    Res.string.tx_on_statement_none,
                    statementMonthLabel(date.yearMonth, uiState.today, inSentence = true),
                )
                onStatement -> statementMonthLabel(date.yearMonth, uiState.today, inSentence = false)
                else -> stringResource(
                    Res.string.tx_on_statement_off,
                    statementMonthLabel(counting, uiState.today, inSentence = true),
                )
            },
            checked = onStatement,
            enabled = !uiState.saving,
            onCheckedChange = { onExecuteIntent(TransactionEditIntent.SetFirstOnStatement(it)) },
        )
    }
    if (uiState.offersSettledChoice) {
        SwitchRow(
            title = stringResource(uiState.settledLabel()),
            subtitle = if (uiState.payment == OccurrencePayment.ON_STATEMENT && date != null) {
                statementMonthLabel(date.yearMonth, uiState.today, inSentence = false)
            } else {
                null
            },
            checked = form.settled,
            onCheckedChange = { onExecuteIntent(TransactionEditIntent.SetSettled(it)) },
        )
    }
}

internal fun TransactionEditUiState.settledLabel(): StringResource {
    val repeating = canRepeat && form.repeat != EntryRepeat.None
    return when {
        payment == OccurrencePayment.ON_STATEMENT -> Res.string.tx_settled_on_statement
        repeating && form.repeat == EntryRepeat.Installments -> Res.string.tx_settled_first_installment
        repeating && form.type == TransactionType.INCOME -> Res.string.tx_settled_first_income
        repeating -> Res.string.tx_settled_first_expense
        form.type == TransactionType.INCOME -> Res.string.tx_settled_income
        form.type == TransactionType.TRANSFER -> Res.string.tx_settled_transfer
        else -> Res.string.tx_settled_expense
    }
}

@Composable
private fun statementMonthLabel(month: YearMonth, today: LocalDate?, inSentence: Boolean): String {
    val showYear = today != null && month.year != today.year
    return if (inSentence) {
        monthInSentence(month, showYear)
    } else if (showYear) {
        monthNameWithYear(fullMonthName(month.month.ordinal + 1), month.year)
    } else {
        fullMonthName(month.month.ordinal + 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RepeatSection(
    uiState: TransactionEditUiState,
    installmentsRequester: BringIntoViewRequester,
    repeatRequester: BringIntoViewRequester,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    Column(
        modifier = Modifier.padding(vertical = VelorTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        Field(label = stringResource(Res.string.tx_repeat)) { fieldModifier ->
            FlowRow(
                modifier = fieldModifier,
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
            ) {
                Chip(
                    text = stringResource(Res.string.tx_repeat_none),
                    selected = form.repeat == EntryRepeat.None,
                    enabled = !uiState.saving,
                    onClick = { onExecuteIntent(TransactionEditIntent.SetRepeat(EntryRepeat.None)) },
                )
                if (form.type == TransactionType.EXPENSE) {
                    Chip(
                        text = stringResource(Res.string.tx_repeat_installments),
                        selected = form.repeat == EntryRepeat.Installments,
                        enabled = !uiState.saving,
                        onClick = { onExecuteIntent(TransactionEditIntent.SetRepeat(EntryRepeat.Installments)) },
                    )
                }
                Chip(
                    text = stringResource(Res.string.tx_repeat_monthly),
                    selected = form.repeat == EntryRepeat.Monthly,
                    enabled = !uiState.saving,
                    onClick = { onExecuteIntent(TransactionEditIntent.SetRepeat(EntryRepeat.Monthly)) },
                )
            }
        }
        when (form.repeat) {
            EntryRepeat.Installments -> InstallmentFields(uiState, installmentsRequester, onExecuteIntent)
            EntryRepeat.Monthly -> form.date?.let { date ->
                Text(
                    text = stringResource(
                        when {
                            date.day > MONTH_SHORTEST_DAYS && !uiState.isNew ->
                                Res.string.tx_monthly_info_short_from_this
                            date.day > MONTH_SHORTEST_DAYS -> Res.string.tx_monthly_info_short
                            !uiState.isNew -> Res.string.tx_monthly_info_from_this
                            else -> Res.string.tx_monthly_info
                        },
                        date.day,
                    ),
                    variant = TextVariant.BodySmall,
                    color = VelorTheme.colors.muted,
                )
                if (uiState.monthlyStartTooOld) {
                    FieldError(
                        modifier = Modifier.bringIntoViewRequester(repeatRequester),
                        text = stringResource(
                            Res.string.tx_monthly_start_old,
                            FinanceLimits.MONTHLY_START_MAX_MONTHS_BACK,
                        ),
                    )
                } else if (uiState.overdueOnCreation > 0) {
                    Text(
                        text = pluralStringResource(
                            Res.plurals.tx_monthly_overdue,
                            uiState.overdueOnCreation,
                            uiState.overdueOnCreation,
                        ),
                        variant = TextVariant.BodySmall,
                    )
                }
            }
            EntryRepeat.None -> Unit
        }
    }
}

@Composable
private fun InstallmentFields(
    uiState: TransactionEditUiState,
    errorRequester: BringIntoViewRequester,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    val error = uiState.installmentError
    val focusManager = LocalFocusManager.current
    val label = stringResource(Res.string.tx_installment_count)
    val errorText = error?.let {
        stringResource(
            if (it == FinanceError.AmountTooSmallForInstallments) {
                Res.string.tx_installment_error_small
            } else {
                Res.string.tx_installment_error_count
            },
        )
    }
    val stacked = LocalDensity.current.fontScale >= STACK_FONT_SCALE
    val stepper: @Composable () -> Unit = {
        StepperField(
            modifier = Modifier.width(installmentStepperWidth).bringIntoViewRequester(errorRequester),
            label = label,
            value = form.installmentCount.takeIf { it.isNotEmpty() }?.let { "$it$TIMES_SIGN" }.orEmpty(),
            symbols = StepperSymbols.PlusMinus,
            previousDescription = stringResource(Res.string.tx_installment_less),
            nextDescription = stringResource(Res.string.tx_installment_more),
            onPrevious = if (form.steppedInstallments(forward = false) != null) {
                { onExecuteIntent(TransactionEditIntent.StepInstallments(forward = false)) }
            } else {
                null
            },
            onNext = if (form.steppedInstallments(forward = true) != null) {
                { onExecuteIntent(TransactionEditIntent.StepInstallments(forward = true)) }
            } else {
                null
            },
            error = errorText,
            showError = false,
            enabled = !uiState.saving,
            onClick = {
                focusManager.clearFocus()
                onExecuteIntent(TransactionEditIntent.SetPicker(EntryPicker.Installments))
            },
        )
    }
    val modes: @Composable (Modifier) -> Unit = { modifier ->
        SegmentedControl(
            modifier = modifier,
            options = listOf(
                stringResource(Res.string.tx_installment_mode_total),
                stringResource(Res.string.tx_installment_mode_each),
            ),
            selectedIndex = InstallmentAmountMode.entries.indexOf(form.installmentMode),
            enabled = !uiState.saving,
            onSelect = { onExecuteIntent(TransactionEditIntent.SetInstallmentMode(InstallmentAmountMode.entries[it])) },
        )
    }
    if (stacked) {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            stepper()
            modes(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            stepper()
            modes(Modifier.weight(1f))
        }
    }
    if (errorText != null) FieldError(text = errorText)
    val plan = (uiState.installmentPlan as? FinanceResult.Success)?.value
    if (plan != null) {
        val masked = LocalPrivacy.current && form.amount.prefilled
        val hiddenLabel = stringResource(DesignSystemRes.string.money_hidden)
        val lastDate = dayMonthYearText(plan.lastDate)
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
            Text(
                modifier = if (masked) Modifier.clearAndSetSemantics { contentDescription = hiddenLabel } else Modifier,
                text = if (masked) HIDDEN_AMOUNT else plan.partsText(uiState.currency),
                variant = TextVariant.BodyMedium,
            )
            val total = stringResource(
                Res.string.tx_installment_preview_total,
                if (masked) HIDDEN_AMOUNT else formatMoney(plan.totalCents, uiState.currency),
                lastDate,
            )
            val totalHidden = stringResource(Res.string.tx_installment_preview_total, hiddenLabel, lastDate)
            Text(
                modifier = if (masked) Modifier.clearAndSetSemantics { contentDescription = totalHidden } else Modifier,
                text = total,
                variant = TextVariant.BodySmall,
                color = VelorTheme.colors.muted,
            )
            if (!uiState.isNew) {
                Text(
                    text = stringResource(Res.string.tx_installment_becomes_first),
                    variant = TextVariant.BodySmall,
                    color = VelorTheme.colors.muted,
                )
            }
        }
    }
}

@Composable
private fun InstallmentPlan.partsText(currencyCode: String): String {
    val count = parts.size
    val first = parts.first()
    val firstRun = parts.takeWhile { it == first }.size
    return when {
        count <= PREVIEW_LIST_MAX -> parts.joinToString(" + ") { formatMoney(it, currencyCode) }
        firstRun == count ->
            stringResource(Res.string.tx_installment_preview_each, count, formatMoney(first, currencyCode))
        else -> stringResource(
            Res.string.tx_installment_preview_split,
            firstRun,
            formatMoney(first, currencyCode),
            count - firstRun,
            formatMoney(parts.last(), currencyCode),
        )
    }
}
