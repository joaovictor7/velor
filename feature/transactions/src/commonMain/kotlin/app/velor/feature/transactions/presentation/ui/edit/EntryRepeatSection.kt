package app.velor.feature.transactions.presentation.ui.edit

import app.velor.feature.transactions.resources.tx_yearly_leap_day
import app.velor.feature.transactions.resources.tx_yearly_info
import app.velor.feature.transactions.resources.tx_series_yearly_marks_spoken
import app.velor.feature.transactions.resources.tx_repeat_yearly
import kotlinx.datetime.Month
import app.velor.core.domain.finance.rule.nextYearlyDate
import app.velor.core.domain.finance.model.SeriesKind
import androidx.compose.foundation.layout.BoxWithConstraints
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
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.field.Field
import app.velor.core.designsystem.component.field.FieldError
import app.velor.core.designsystem.component.list.SwitchRow
import app.velor.core.designsystem.component.segmented.SegmentedControl
import app.velor.core.designsystem.component.segmented.SegmentedOption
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
import app.velor.feature.transactions.resources.tx_monthly_per_year
import app.velor.feature.transactions.resources.tx_repeat_installments_spoken
import app.velor.feature.transactions.resources.tx_settled_on_statement_month
import app.velor.feature.transactions.resources.tx_monthly_overdue
import app.velor.feature.transactions.resources.tx_monthly_start_old
import app.velor.feature.transactions.resources.tx_on_statement_off
import app.velor.feature.transactions.resources.tx_on_statement_none
import app.velor.feature.transactions.resources.tx_on_statement_title
import app.velor.feature.transactions.resources.tx_repeat_installments
import app.velor.feature.transactions.resources.tx_repeat_monthly
import app.velor.feature.transactions.resources.tx_repeat_none
import app.velor.feature.transactions.resources.series_edit_next_monthly_text
import app.velor.feature.transactions.resources.series_edit_only_this_text
import app.velor.feature.transactions.resources.tx_installment_becomes_first
import app.velor.feature.transactions.resources.tx_monthly_info_from_this
import app.velor.feature.transactions.resources.tx_series_monthly_marks_spoken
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
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.YearMonth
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
private const val STACKED_REPEAT_COLUMNS = 2
private const val MONTHS_PER_YEAR = 12
private const val MONTH_SHORTEST_DAYS = 28
private val repeatSegmentMinWidth = VelorTheme.sizing.controlSm + VelorTheme.spacing.lg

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
        val spoken = stringResource(
            if (info.stored.kind == SeriesKind.YEARLY) {
                Res.string.tx_series_yearly_marks_spoken
            } else {
                Res.string.tx_series_monthly_marks_spoken
            },
            text,
        )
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
internal fun StatementRow(
    uiState: TransactionEditUiState,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val date = uiState.form.date ?: return
    if (!uiState.offersStatementChoice) return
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

@Composable
internal fun TransactionEditUiState.settledText(): String {
    val date = form.date
    return if (payment == OccurrencePayment.ON_STATEMENT && date != null) {
        stringResource(Res.string.tx_settled_on_statement_month, statementMonthLabel(date.yearMonth, today, true))
    } else {
        stringResource(settledLabel())
    }
}

private fun TransactionEditUiState.settledLabel(): StringResource {
    val repeating = canRepeat && form.repeat != EntryRepeat.None
    return when {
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

@Composable
internal fun RepeatSection(
    uiState: TransactionEditUiState,
    installmentsRequester: BringIntoViewRequester,
    repeatRequester: BringIntoViewRequester,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    val repeats = EntryRepeat.entries.filter {
        it != EntryRepeat.Installments || form.type == TransactionType.EXPENSE
    }
    val options = repeats.map {
        SegmentedOption(text = stringResource(it.label()), description = stringResource(it.spokenLabel()))
    }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val fontScale = LocalDensity.current.fontScale
        val rowMinWidth = repeatSegmentMinWidth * options.size * fontScale.coerceAtLeast(1f)
        val stacked = fontScale >= STACK_FONT_SCALE || maxWidth < rowMinWidth
        SegmentedControl(
            modifier = Modifier.fillMaxWidth(),
            options = options,
            selectedIndex = repeats.indexOf(form.repeat),
            enabled = !uiState.saving,
            columns = if (stacked) STACKED_REPEAT_COLUMNS else options.size,
            onSelect = { onExecuteIntent(TransactionEditIntent.SetRepeat(repeats[it])) },
        )
    }
    when (form.repeat) {
        EntryRepeat.Installments -> InstallmentFields(uiState, installmentsRequester, onExecuteIntent)
        EntryRepeat.Monthly, EntryRepeat.Yearly -> RecurringInfo(uiState, repeatRequester)
        EntryRepeat.None -> Unit
    }
}

internal fun EntryRepeat.label() = when (this) {
    EntryRepeat.None -> Res.string.tx_repeat_none
    EntryRepeat.Installments -> Res.string.tx_repeat_installments
    EntryRepeat.Monthly -> Res.string.tx_repeat_monthly
    EntryRepeat.Yearly -> Res.string.tx_repeat_yearly
}

private fun EntryRepeat.spokenLabel() =
    if (this == EntryRepeat.Installments) Res.string.tx_repeat_installments_spoken else label()

@Composable
private fun RecurringInfo(uiState: TransactionEditUiState, errorRequester: BringIntoViewRequester) {
    val date = uiState.form.date ?: return
    if (uiState.form.repeat == EntryRepeat.Yearly) YearlyDates(uiState, date) else MonthlyDates(uiState, date)
    if (uiState.monthlyStartTooOld) {
        FieldError(
            modifier = Modifier.bringIntoViewRequester(errorRequester),
            text = stringResource(Res.string.tx_monthly_start_old, FinanceLimits.MONTHLY_START_MAX_MONTHS_BACK),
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

@Composable
private fun YearlyDates(uiState: TransactionEditUiState, date: LocalDate) {
    val today = uiState.today ?: return
    val muted = VelorTheme.colors.muted
    Text(
        text = stringResource(Res.string.tx_yearly_info, dayMonthYearText(nextYearlyDate(date, today))),
        variant = TextVariant.BodySmall,
        color = muted,
    )
    if (date.month == Month.FEBRUARY && date.day > MONTH_SHORTEST_DAYS) {
        Text(text = stringResource(Res.string.tx_yearly_leap_day), variant = TextVariant.BodySmall, color = muted)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthlyDates(uiState: TransactionEditUiState, date: LocalDate) {
    val form = uiState.form
    val muted = VelorTheme.colors.muted
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
    ) {
        Text(
            text = stringResource(
                if (uiState.isNew) Res.string.tx_monthly_info else Res.string.tx_monthly_info_from_this,
                date.day,
            ),
            variant = TextVariant.BodySmall,
            color = muted,
        )
        if (form.amount.magnitudeCents > 0L) {
            val masked = LocalPrivacy.current && form.amount.prefilled
            val yearly = formatMoney(form.amount.magnitudeCents * MONTHS_PER_YEAR, uiState.currency)
            val hiddenLabel = stringResource(DesignSystemRes.string.money_hidden)
            val spoken = stringResource(Res.string.tx_monthly_per_year, hiddenLabel)
            Text(
                modifier = if (masked) Modifier.clearAndSetSemantics { contentDescription = spoken } else Modifier,
                text = stringResource(Res.string.tx_monthly_per_year, if (masked) HIDDEN_AMOUNT else yearly),
                variant = TextVariant.BodySmall,
            )
        }
    }
    if (date.day > MONTH_SHORTEST_DAYS) {
        Text(text = stringResource(Res.string.tx_series_day_short), variant = TextVariant.BodySmall, color = muted)
    }
}
