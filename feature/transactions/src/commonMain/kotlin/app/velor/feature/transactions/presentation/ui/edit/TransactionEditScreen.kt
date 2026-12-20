package app.velor.feature.transactions.presentation.ui.edit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.common.extension.fromDateToString
import app.velor.core.designsystem.component.amount.AmountDisplay
import app.velor.core.designsystem.component.amount.AmountField
import app.velor.core.designsystem.component.amount.AmountKeypad
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.chip.Chip
import app.velor.core.designsystem.component.dialog.DateDialog
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.currency.currencyName
import app.velor.core.designsystem.component.field.Field
import app.velor.core.designsystem.component.field.FieldError
import app.velor.core.designsystem.component.form.FormCloseGuard
import app.velor.core.designsystem.component.list.ListRow
import app.velor.core.designsystem.component.list.SwitchRow
import app.velor.core.designsystem.component.parse.ParseCard
import app.velor.core.designsystem.component.parse.ParsePiece
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.scaffold.HeaderSlot
import app.velor.core.designsystem.component.scaffold.rememberHeaderInScroll
import app.velor.core.designsystem.component.segmented.SegmentedControl
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.designsystem.component.category.CategoryBadge
import app.velor.core.designsystem.component.category.CategoryTileItem
import app.velor.core.designsystem.component.category.CategoryTileRow
import app.velor.core.designsystem.component.category.drawable
import app.velor.core.designsystem.component.field.SelectField
import app.velor.core.designsystem.component.field.StepperField
import app.velor.core.designsystem.component.field.enums.StepperSymbols
import app.velor.core.designsystem.component.installment.InstallmentPurchaseSummary
import app.velor.core.designsystem.component.installment.InstallmentRangeMarks
import app.velor.core.designsystem.component.flow.color
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.flow.icon
import app.velor.core.designsystem.component.segmented.SegmentedOption
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.transfer.TransferCard
import app.velor.core.designsystem.component.transfer.TransferSide
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.designsystem.component.textfield.rememberSyncedTextFieldState
import app.velor.core.designsystem.component.textfield.digitsLimit
import app.velor.core.designsystem.component.textfield.textLimit
import app.velor.core.designsystem.resources.ic_calendar
import app.velor.core.designsystem.resources.ic_check
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.resources.ic_close
import app.velor.core.designsystem.resources.ic_exchange_medium
import app.velor.core.designsystem.resources.ic_more
import app.velor.core.designsystem.resources.ic_recurrence
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.formatMoney
import app.velor.core.designsystem.resources.field_value_description
import app.velor.core.designsystem.resources.money_hidden
import app.velor.core.designsystem.util.HIDDEN_AMOUNT
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.util.fullMonthName
import app.velor.core.designsystem.util.shortMonthName
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.OccurrencePayment
import app.velor.core.router.model.NavigationModel
import app.velor.core.domain.finance.rule.countingMonth
import app.velor.core.router.navkey.transactions.SeriesEditScope
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.AccountOption
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.CategoryOption
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.SaveIssue
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryForm
import app.velor.feature.transactions.domain.quickentry.QuickEntryWarning
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryRepeat
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.QuickEntryMerge
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.SeriesEditInfo
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.QuickPiece
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.InstallmentAmountMode
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.InstallmentPlan
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryField
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryPicker
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryStatus
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntentReceiver
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditUiEvent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditUiState
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransferSideView
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.tx_account
import app.velor.feature.transactions.resources.tx_account_error
import app.velor.feature.transactions.resources.tx_account_from_error
import app.velor.feature.transactions.resources.tx_account_missing_error
import app.velor.feature.transactions.resources.tx_account_picker_from
import app.velor.feature.transactions.resources.tx_account_picker_title
import app.velor.feature.transactions.resources.tx_account_picker_to
import app.velor.feature.transactions.resources.tx_account_swap
import app.velor.feature.transactions.resources.tx_amount_edit
import app.velor.feature.transactions.resources.tx_amount_error
import app.velor.feature.transactions.resources.tx_category
import app.velor.feature.transactions.resources.tx_category_choose
import app.velor.feature.transactions.resources.tx_category_error
import app.velor.feature.transactions.resources.tx_category_new
import app.velor.feature.transactions.resources.tx_close
import app.velor.feature.transactions.resources.tx_counter_amount_error
import app.velor.feature.transactions.resources.tx_counter_amount_label
import app.velor.feature.transactions.resources.tx_counter_error
import app.velor.feature.transactions.resources.tx_currency_changed
import app.velor.feature.transactions.resources.tx_error_counter_unexpected
import app.velor.feature.transactions.resources.tx_error_currency_mismatch
import app.velor.feature.transactions.resources.tx_date
import app.velor.feature.transactions.resources.tx_date_next
import app.velor.feature.transactions.resources.tx_date_previous
import app.velor.feature.transactions.resources.tx_date_tomorrow
import app.velor.feature.transactions.resources.tx_date_today
import app.velor.feature.transactions.resources.tx_date_yesterday
import app.velor.feature.transactions.resources.tx_description
import app.velor.feature.transactions.resources.tx_description_expense
import app.velor.feature.transactions.resources.tx_description_income
import app.velor.feature.transactions.resources.tx_description_quick
import app.velor.feature.transactions.resources.tx_description_transfer
import app.velor.feature.transactions.resources.tx_error_generic
import app.velor.feature.transactions.resources.tx_error_load_text
import app.velor.feature.transactions.resources.tx_error_load_title
import app.velor.feature.transactions.resources.tx_future_pending
import app.velor.feature.transactions.resources.tx_installment_count
import app.velor.feature.transactions.resources.tx_installment_less
import app.velor.feature.transactions.resources.tx_installment_more
import app.velor.feature.transactions.resources.tx_installment_option_spoken
import app.velor.feature.transactions.resources.tx_installment_option_spoken_plain
import app.velor.feature.transactions.resources.tx_installment_option_total
import app.velor.feature.transactions.resources.tx_installment_option_total_hidden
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
import app.velor.feature.transactions.resources.tx_more
import app.velor.feature.transactions.resources.tx_more_options
import app.velor.feature.transactions.resources.tx_no_accounts_action
import app.velor.feature.transactions.resources.tx_no_accounts_text
import app.velor.feature.transactions.resources.tx_no_accounts_title
import app.velor.feature.transactions.resources.tx_not_editable
import app.velor.feature.transactions.resources.tx_not_found
import app.velor.feature.transactions.resources.tx_month_with_year
import app.velor.feature.transactions.resources.tx_months_lowercase
import app.velor.feature.transactions.resources.tx_on_statement_off
import app.velor.feature.transactions.resources.tx_on_statement_none
import app.velor.feature.transactions.resources.tx_on_statement_title
import app.velor.feature.transactions.resources.tx_out_of_calc
import app.velor.feature.transactions.resources.tx_out_of_calc_text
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
import app.velor.feature.transactions.resources.tx_repeat
import app.velor.feature.transactions.resources.tx_repeat_installments
import app.velor.feature.transactions.resources.tx_repeat_monthly
import app.velor.feature.transactions.resources.tx_repeat_none
import app.velor.feature.transactions.resources.tx_save_changes
import app.velor.feature.transactions.resources.tx_save_expense
import app.velor.feature.transactions.resources.tx_save_income
import app.velor.feature.transactions.resources.tx_save_transfer
import app.velor.feature.transactions.resources.tx_transfer_pending_note
import app.velor.feature.transactions.resources.series_edit_next_monthly_text
import app.velor.feature.transactions.resources.series_edit_only_this
import app.velor.feature.transactions.resources.series_edit_only_this_text
import app.velor.feature.transactions.resources.series_edit_this_and_next
import app.velor.feature.transactions.resources.tx_adjustment_title
import app.velor.feature.transactions.resources.tx_error_future_settlement
import app.velor.feature.transactions.resources.tx_error_amount_too_large
import app.velor.feature.transactions.resources.tx_error_nothing_pending
import app.velor.feature.transactions.resources.tx_installment_becomes_first
import app.velor.feature.transactions.resources.tx_monthly_info_from_this
import app.velor.feature.transactions.resources.tx_monthly_info_short_from_this
import app.velor.feature.transactions.resources.tx_series_monthly_marks_spoken
import app.velor.feature.transactions.resources.tx_series_title_installment
import app.velor.feature.transactions.resources.tx_series_title_monthly
import app.velor.feature.transactions.resources.tx_settled_on_statement
import app.velor.feature.transactions.resources.tx_series_day
import app.velor.feature.transactions.resources.tx_series_day_error
import app.velor.feature.transactions.resources.tx_series_day_hint
import app.velor.feature.transactions.resources.tx_series_day_short
import app.velor.feature.transactions.resources.tx_series_differs
import app.velor.feature.transactions.resources.tx_series_paid_on_creation
import app.velor.feature.transactions.resources.tx_series_to_statement
import app.velor.feature.transactions.resources.tx_settled_expense
import app.velor.feature.transactions.resources.tx_settled_first_expense
import app.velor.feature.transactions.resources.tx_settled_first_income
import app.velor.feature.transactions.resources.tx_settled_first_installment
import app.velor.feature.transactions.resources.tx_settled_income
import app.velor.feature.transactions.resources.tx_settled_transfer
import app.velor.feature.transactions.resources.tx_title_edit
import app.velor.feature.transactions.resources.tx_title_new
import app.velor.feature.transactions.resources.tx_transfer_needs_two
import app.velor.feature.transactions.resources.tx_type_expense
import app.velor.feature.transactions.resources.tx_type_income
import app.velor.feature.transactions.resources.tx_type_transfer
import kotlinx.coroutines.flow.Flow
import kotlin.math.abs
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.designsystem.resources.parse_understood
import app.velor.core.ui.resources.Res as UiRes
import app.velor.core.ui.resources.try_again

private val contentMaxWidth = VelorTheme.sizing.maxWidthContent
private val pickerMaxHeight = VelorTheme.sizing.maxHeightList
private const val MONTH_SHORTEST_DAYS = 28
private const val DAY_MAX_DIGITS = 2
private const val MONTHLY_MARKS = 12
private const val MONTHLY_MARK_FROM = 4
private const val PREVIEW_LIST_MAX = 4
private const val TIMES_SIGN = "\u00D7"
private const val ICON_FONT_SCALE_LIMIT = 1.3f
private const val DATE_FIELD_WEIGHT = 1.3f
private val pairFieldChrome = VelorTheme.spacing.xs * 3 + VelorTheme.spacing.sm +
    VelorTheme.sizing.controlXs + VelorTheme.sizing.iconSm
private val pairFieldText = VelorTheme.sizing.controlLg
private val installmentStepperWidth = VelorTheme.sizing.controlSm * 2 + VelorTheme.sizing.controlMd
private val iconsMinWidth = VelorTheme.sizing.maxWidthForm / 4 * 3
private val entryTypes = listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER)

@Composable
internal fun TransactionEditScreen(
    uiState: TransactionEditUiState,
    uiEvent: Flow<TransactionEditUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    onBack: () -> Unit = {},
) {
    UiEventsObserver(uiEvent) { event ->
        when (event) {
            is TransactionEditUiEvent.NavigateTo -> onNavigate(event.navigationModel)
        }
    }
    FormCloseGuard(
        status = uiState.formStatus,
        dirty = uiState.dirty,
        onRequestClose = { onExecuteIntent(TransactionEditIntent.RequestClose) },
        onKeepEditing = { onExecuteIntent(TransactionEditIntent.KeepEditing) },
        onDiscard = { onExecuteIntent(TransactionEditIntent.Discard) },
        onClosed = onBack,
    )
    val ready = uiState.status == EntryStatus.Ready
    val density = LocalDensity.current
    val systemBars = WindowInsets.systemBars
    val compactHeight = with(density) {
        entryNeedsCompactLayout(
            windowHeight = LocalWindowInfo.current.containerSize.height.toDp(),
            systemBarsHeight = (systemBars.getTop(density) + systemBars.getBottom(density)).toDp(),
            fontScale = fontScale,
        )
    }
    val focusManager = LocalFocusManager.current
    val quickPreview = uiState.quickPreview
    val flow = uiState.amountFlow()
    val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val saveButton: @Composable () -> Unit = {
        Button(
            modifier = Modifier.fillMaxWidth().padding(vertical = VelorTheme.spacing.sm),
            text = stringResource(uiState.saveLabel()),
            enabled = !uiState.transferBlocked,
            loading = uiState.saving,
            flow = flow,
            icon = flow?.icon,
            onClick = {
                focusManager.clearFocus()
                onExecuteIntent(TransactionEditIntent.Save)
            },
        )
    }
    val typingQuick = imeOpen && quickPreview != null
    val keypad: @Composable (Modifier) -> Unit = { keypadModifier ->
        AmountKeypad(
            modifier = keypadModifier,
            signed = uiState.isAdjustment,
            onKey = { onExecuteIntent(TransactionEditIntent.PressAmountKey(it)) },
        )
    }
    val showKeypad = ready && uiState.keypadVisible && !imeOpen
    val counterOnTop = ready && compactHeight && showKeypad && uiState.crossCurrency &&
        uiState.counterAmountActive
    val errorScroll = remember { EntryField.entries.associateWith { BringIntoViewRequester() } }
    LaunchedEffect(uiState.errorFocus) {
        uiState.errorFocus?.let { errorScroll.getValue(it.field).bringIntoView() }
    }
    val headerInScroll = rememberHeaderInScroll() || typingQuick
    val header: @Composable () -> Unit = {
        EntryHeader(uiState = uiState, ready = ready, compact = compactHeight, onExecuteIntent = onExecuteIntent)
    }
    val topBar: (@Composable () -> Unit)? = if (headerInScroll) {
        null
    } else {
        { ContentContainer(maxWidth = contentMaxWidth, header = header) }
    }
    AppScaffold(topBar = topBar) {
        ContentContainer(modifier = Modifier.fillMaxSize().imePadding(), maxWidth = contentMaxWidth) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (ready && uiState.keypadVisible) {
                    Box(modifier = Modifier.padding(bottom = VelorTheme.spacing.md)) {
                        AmountSection(
                            uiState = uiState,
                            requester = errorScroll.getValue(EntryField.Amount),
                            onExecuteIntent = onExecuteIntent,
                            counterField = if (counterOnTop) {
                                {
                                    CounterAmountField(
                                        uiState = uiState,
                                        requester = errorScroll.getValue(EntryField.CounterAmount),
                                        scrollIntoView = false,
                                        onExecuteIntent = onExecuteIntent,
                                    )
                                }
                            } else {
                                null
                            },
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f, fill = true).verticalScroll(rememberScrollState()),
                ) {
                    if (headerInScroll) HeaderSlot(header)
                    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
                        if (ready && compactHeight && showKeypad) keypad(Modifier)
                        when (uiState.status) {
                            EntryStatus.Loading -> Unit
                            EntryStatus.Ready -> EntryBody(
                                uiState = uiState,
                                quickPreview = quickPreview,
                                errorScroll = errorScroll,
                                showKeypad = showKeypad,
                                counterOnTop = counterOnTop,
                                onExecuteIntent = onExecuteIntent,
                            )
                            EntryStatus.Failed -> EmptyState(
                                title = stringResource(Res.string.tx_error_load_title),
                                text = stringResource(Res.string.tx_error_load_text),
                                action = {
                                    Button(
                                        text = stringResource(UiRes.string.try_again),
                                        onClick = { onExecuteIntent(TransactionEditIntent.Retry) },
                                    )
                                },
                            )
                            EntryStatus.NotFound -> EmptyState(title = stringResource(Res.string.tx_not_found))
                            EntryStatus.NotEditable -> EmptyState(title = stringResource(Res.string.tx_not_editable))
                            EntryStatus.NoAccounts -> EmptyState(
                                title = stringResource(Res.string.tx_no_accounts_title),
                                text = stringResource(Res.string.tx_no_accounts_text),
                                action = {
                                    Button(
                                        text = stringResource(Res.string.tx_no_accounts_action),
                                        onClick = { onExecuteIntent(TransactionEditIntent.CreateAccount) },
                                    )
                                },
                            )
                        }
                        if (ready && compactHeight) saveButton()
                    }
                }
                if (ready && !compactHeight && !typingQuick) {
                    if (showKeypad) keypad(Modifier.padding(top = VelorTheme.spacing.sm))
                    saveButton()
                }
            }
        }
    }
    if (ready) Overlays(uiState = uiState, onExecuteIntent = onExecuteIntent)
}

private fun String.inSentence(code: String) =
    if (this == code || getOrNull(1)?.isUpperCase() == true) this else replaceFirstChar { it.lowercase() }

private fun TransactionEditUiState.saveLabel(): StringResource = when {
    !isNew || series != null -> Res.string.tx_save_changes
    form.type == TransactionType.INCOME -> Res.string.tx_save_income
    form.type == TransactionType.TRANSFER -> Res.string.tx_save_transfer
    else -> Res.string.tx_save_expense
}

@Composable
private fun TransactionEditUiState.headerTitle(): String {
    val info = series
    return when {
        info != null && info.installment && info.position != null && info.count != null ->
            stringResource(Res.string.tx_series_title_installment, info.position, info.count)
        info != null -> stringResource(Res.string.tx_series_title_monthly)
        isAdjustment -> stringResource(Res.string.tx_adjustment_title)
        else -> stringResource(if (isNew) Res.string.tx_title_new else Res.string.tx_title_edit)
    }
}

@Composable
private fun EntryHeader(
    uiState: TransactionEditUiState,
    ready: Boolean,
    compact: Boolean,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val closeLabel = stringResource(Res.string.tx_close)
    val close: @Composable () -> Unit = {
        IconButton(onClick = { onExecuteIntent(TransactionEditIntent.RequestClose) }) {
            Icon(
                modifier = Modifier.size(VelorTheme.sizing.iconMd),
                painter = painterResource(DesignSystemRes.drawable.ic_close),
                contentDescription = closeLabel,
            )
        }
    }
    val types: @Composable (Modifier) -> Unit = { modifier ->
        BoxWithConstraints(modifier = modifier) {
            val withIcons = LocalDensity.current.fontScale < ICON_FONT_SCALE_LIMIT && maxWidth >= iconsMinWidth
            val options = entryTypes.map { type ->
                val flow = type.flowType()
                SegmentedOption(
                    text = stringResource(type.label()),
                    icon = if (withIcons) flow.icon else null,
                    selectedColor = flow.color(),
                )
            }
            SegmentedControl(
                modifier = Modifier.fillMaxWidth(),
                options = options,
                selectedIndex = entryTypes.indexOf(uiState.form.type),
                enabled = !uiState.saving,
                onSelect = { onExecuteIntent(TransactionEditIntent.SetType(entryTypes[it])) },
            )
        }
    }
    val showTypes = uiState.series == null && !uiState.isAdjustment
    val title: @Composable () -> Unit = {
        Column {
            Text(text = uiState.headerTitle(), variant = TextVariant.Title)
            uiState.series?.let { info ->
                Text(
                    text = stringResource(
                        if (info.thisOnly) Res.string.series_edit_only_this else Res.string.series_edit_this_and_next,
                    ),
                    variant = TextVariant.Caption,
                    color = VelorTheme.colors.muted,
                )
            }
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            close()
            if (compact && ready && showTypes) types(Modifier.weight(1f)) else title()
        }
        if (!compact && ready && showTypes) types(Modifier.fillMaxWidth())
    }
}

@Composable
private fun EntryBody(
    uiState: TransactionEditUiState,
    quickPreview: QuickEntryMerge?,
    errorScroll: Map<EntryField, BringIntoViewRequester>,
    showKeypad: Boolean,
    counterOnTop: Boolean,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    val colors = VelorTheme.colors
    val transfer = form.type == TransactionType.TRANSFER
    val keypad = uiState.keypadVisible
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
        if (uiState.series?.differsFromSeries == true) {
            Text(
                text = stringResource(Res.string.tx_series_differs),
                variant = TextVariant.BodySmall,
                color = colors.muted,
            )
        }
        if (!keypad) {
            AmountSection(
                uiState = uiState,
                requester = errorScroll.getValue(EntryField.Amount),
                onExecuteIntent = onExecuteIntent,
            )
        }
        if (!transfer && !uiState.isAdjustment) {
            CategoryChoice(
                uiState = uiState,
                requester = errorScroll.getValue(EntryField.Category),
                onExecuteIntent = onExecuteIntent,
            )
        }
        AccountsAndDate(
            uiState = uiState,
            errorScroll = errorScroll,
            showKeypad = showKeypad,
            counterOnTop = counterOnTop,
            onExecuteIntent = onExecuteIntent,
        )
        val descriptionState = rememberSyncedTextFieldState(form.description) {
            onExecuteIntent(TransactionEditIntent.SetDescription(it))
        }
        Field(label = stringResource(Res.string.tx_description)) { fieldModifier ->
            TextField(
                modifier = fieldModifier.fillMaxWidth().onFocusChanged {
                    if (it.isFocused) onExecuteIntent(TransactionEditIntent.SetKeypadVisible(false))
                },
                state = descriptionState,
                placeholderText = stringResource(
                    when {
                        form.type == TransactionType.INCOME -> Res.string.tx_description_income
                        form.type == TransactionType.TRANSFER -> Res.string.tx_description_transfer
                        uiState.quick.enabled -> Res.string.tx_description_quick
                        else -> Res.string.tx_description_expense
                    },
                ),
                inputTransformation = textLimit(FinanceLimits.DESCRIPTION_MAX_LENGTH),
            )
        }
        if (quickPreview != null) {
            QuickEntryCard(uiState = uiState, preview = quickPreview, onExecuteIntent = onExecuteIntent)
        }
        if (keypad) {
            QuickOptions(uiState = uiState, onExecuteIntent = onExecuteIntent)
        } else {
            SwapChip(uiState = uiState, onExecuteIntent = onExecuteIntent)
            if (uiState.series?.thisOnly == false) {
                DayField(
                    uiState = uiState,
                    requester = errorScroll.getValue(EntryField.Day),
                    onExecuteIntent = onExecuteIntent,
                )
            }
            Column {
                if (uiState.canRepeat) {
                    RepeatSection(
                        uiState = uiState,
                        installmentsRequester = errorScroll.getValue(EntryField.Installments),
                        repeatRequester = errorScroll.getValue(EntryField.Repeat),
                        onExecuteIntent = onExecuteIntent,
                    )
                }
                SeriesSummary(uiState = uiState)
                SettledRow(uiState = uiState, onExecuteIntent = onExecuteIntent)
                if (!transfer && !uiState.isAdjustment) {
                    MoreOptions(uiState = uiState, onExecuteIntent = onExecuteIntent)
                }
            }
        }
        if (uiState.installmentsCountingAsPaid > 0) {
            Text(
                text = pluralStringResource(
                    Res.plurals.tx_series_to_statement,
                    uiState.installmentsCountingAsPaid,
                    uiState.installmentsCountingAsPaid,
                    uiState.account(form.accountId)?.name.orEmpty(),
                ),
                variant = TextVariant.BodySmall,
            )
        }
        if (uiState.installmentsPaidOnCreation > 0) {
            Text(
                text = pluralStringResource(
                    Res.plurals.tx_series_paid_on_creation,
                    uiState.installmentsPaidOnCreation,
                    uiState.installmentsPaidOnCreation,
                ),
                variant = TextVariant.BodySmall,
            )
        }
        if (transfer && uiState.transferBlocked) {
            Text(
                text = stringResource(Res.string.tx_transfer_needs_two),
                variant = TextVariant.BodySmall,
                color = colors.muted,
            )
        }
        val seriesInfo = uiState.series
        val staysPending = seriesInfo == null || (seriesInfo.thisOnly && uiState.payment == OccurrencePayment.PENDING)
        val paidAhead = uiState.offersSettledChoice && uiState.form.settled
        if (uiState.dateInFuture && staysPending && !uiState.isAdjustment && !uiState.firstInstallmentCountsAsPaid &&
            !paidAhead
        ) {
            Text(
                text = stringResource(Res.string.tx_future_pending),
                variant = TextVariant.BodySmall,
                color = colors.muted,
            )
        }
        if (uiState.saveFailed || uiState.saveIssue != null) {
            FieldError(
                modifier = Modifier.bringIntoViewRequester(errorScroll.getValue(EntryField.Generic)),
                text = stringResource(
                    when (uiState.saveIssue) {
                        SaveIssue.Mismatch -> Res.string.tx_error_currency_mismatch
                        SaveIssue.UnexpectedCounterAmount -> Res.string.tx_error_counter_unexpected
                        SaveIssue.FutureSettlement -> Res.string.tx_error_future_settlement
                        SaveIssue.NothingPending -> Res.string.tx_error_nothing_pending
                        SaveIssue.AmountTooLarge -> Res.string.tx_error_amount_too_large
                        null -> Res.string.tx_error_generic
                    },
                ),
            )
        }
    }
}

@Composable
private fun AmountSection(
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
private fun SwapChip(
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickOptions(
    uiState: TransactionEditUiState,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    val showSettled = uiState.offersSettledChoice
    val showRepeat = uiState.canRepeat
    val showMore = form.type != TransactionType.TRANSFER && !uiState.isAdjustment
    val showSwap = form.type == TransactionType.TRANSFER && form.accountId != null && form.counterAccountId != null
    if (!showSettled && !showRepeat && !showMore && !showSwap) return
    val closeKeypad = { onExecuteIntent(TransactionEditIntent.SetKeypadVisible(false)) }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        if (showSettled) {
            Chip(
                text = stringResource(uiState.settledLabel()),
                selected = form.settled,
                enabled = !uiState.saving,
                leadingIcon = DesignSystemRes.drawable.ic_check,
                onClick = { onExecuteIntent(TransactionEditIntent.SetSettled(!form.settled)) },
            )
        }
        SwapChip(uiState = uiState, onExecuteIntent = onExecuteIntent)
        if (showRepeat) {
            Chip(
                text = when (form.repeat) {
                    EntryRepeat.None -> stringResource(Res.string.tx_repeat_none)
                    EntryRepeat.Monthly -> stringResource(Res.string.tx_repeat_monthly)
                    EntryRepeat.Installments -> form.installmentCount.takeIf { it.isNotEmpty() }
                        ?.let { "$it$TIMES_SIGN" }
                        ?: stringResource(Res.string.tx_repeat_installments)
                },
                selected = form.repeat != EntryRepeat.None,
                enabled = !uiState.saving,
                leadingIcon = DesignSystemRes.drawable.ic_recurrence,
                onClick = closeKeypad,
            )
        }
        if (showMore) {
            val moreLabel = stringResource(Res.string.tx_more)
            Chip(
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = moreLabel
                    role = Role.Button
                    if (!uiState.saving) {
                        onClick {
                            closeKeypad()
                            true
                        }
                    }
                },
                text = moreLabel,
                selected = false,
                enabled = !uiState.saving,
                leadingIcon = DesignSystemRes.drawable.ic_more,
                onClick = closeKeypad,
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
private fun CategoryChoice(
    uiState: TransactionEditUiState,
    requester: BringIntoViewRequester,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val tiles = uiState.categoryTiles
    val label = stringResource(Res.string.tx_category)
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        key(uiState.categoryStripVersion) {
            CategoryTileRow(
                modifier = Modifier.semantics { contentDescription = label },
                items = tiles.map { CategoryTileItem(icon = it.icon, name = it.name) },
                selectedIndex = tiles.indexOfFirst { it.id == uiState.form.categoryId }.takeIf { it >= 0 },
                onSelect = { onExecuteIntent(TransactionEditIntent.SelectCategory(tiles[it].id, fromTile = true)) },
                onSeeAll = { onExecuteIntent(TransactionEditIntent.SetPicker(EntryPicker.Category)) },
            )
        }
        val selectedName = uiState.selectedCategory?.name
        if (selectedName != null && LocalDensity.current.fontScale >= ICON_FONT_SCALE_LIMIT) {
            Text(
                modifier = Modifier.clearAndSetSemantics { },
                text = selectedName,
                variant = TextVariant.BodySmall,
                color = VelorTheme.colors.muted,
            )
        }
        if (uiState.categoryError) {
            FieldError(
                modifier = Modifier.bringIntoViewRequester(requester),
                text = stringResource(Res.string.tx_category_error),
            )
        }
    }
}

@Composable
private fun AccountsAndDate(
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
        }
    }
}

@Composable
private fun CounterAmountField(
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
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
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
private fun dateLabel(date: LocalDate?, today: LocalDate?): String = when {
    date == null -> stringResource(Res.string.tx_category_choose)
    date == today -> stringResource(Res.string.tx_date_today)
    date == today?.minus(1, DateTimeUnit.DAY) -> stringResource(Res.string.tx_date_yesterday)
    date == today?.plus(1, DateTimeUnit.DAY) -> stringResource(Res.string.tx_date_tomorrow)
    else -> {
        val dayAndMonth = "${date.day} ${shortMonthName(date.month.ordinal + 1).lowercase()}"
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

private fun TransactionEditUiState.amountFlow() = if (showsSignedAmount) null else form.type.flowType()

private fun TransactionType.flowType() = when (this) {
    TransactionType.INCOME -> FlowType.Income
    TransactionType.TRANSFER -> FlowType.Transfer
    else -> FlowType.Expense
}

private fun TransactionType.label(): StringResource = when (this) {
    TransactionType.INCOME -> Res.string.tx_type_income
    TransactionType.TRANSFER -> Res.string.tx_type_transfer
    else -> Res.string.tx_type_expense
}

@Composable
private fun QuickEntryCard(
    uiState: TransactionEditUiState,
    preview: QuickEntryMerge,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val focusManager = LocalFocusManager.current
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
                focusManager.clearFocus()
                onExecuteIntent(TransactionEditIntent.ApplyQuickEntry)
            }
        } else {
            null
        },
    )
}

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
            leadingContent = { it.tinyMark(uiState) },
        )
    }
    is QuickPiece.Counter -> uiState.account(id)?.let {
        ParsePiece(text = stringResource(Res.string.tx_quick_to, it.name), leadingContent = { it.tinyMark(uiState) })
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

@Composable
private fun AccountOption.tinyMark(uiState: TransactionEditUiState) {
    Sigla(text = sigla, size = SiglaSize.Tiny, imageUrl = uiState.logoUrl(this))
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

@Composable
private fun DayField(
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
private fun SeriesSummary(uiState: TransactionEditUiState) {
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
private fun SettledRow(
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

private fun TransactionEditUiState.settledLabel(): StringResource {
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
    val name = fullMonthName(month.month.ordinal + 1)
    val shown = if (inSentence && stringResource(Res.string.tx_months_lowercase).toBoolean()) name.lowercase() else name
    return if (today != null && month.year != today.year) {
        stringResource(Res.string.tx_month_with_year, shown, month.year)
    } else {
        shown
    }
}

@Composable
private fun MoreOptions(
    uiState: TransactionEditUiState,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    ListRow(
        title = stringResource(Res.string.tx_more_options),
        onClick = { onExecuteIntent(TransactionEditIntent.ToggleMoreOptions) },
        trailing = {
            Icon(
                modifier = Modifier.size(VelorTheme.sizing.iconMd).rotate(if (uiState.moreOptionsOpen) -90f else 90f),
                painter = painterResource(DesignSystemRes.drawable.ic_chevron_right),
                contentDescription = null,
            )
        },
    )
    if (uiState.moreOptionsOpen) {
        SwitchRow(
            title = stringResource(Res.string.tx_out_of_calc),
            subtitle = stringResource(Res.string.tx_out_of_calc_text),
            checked = uiState.form.excludedFromTotals,
            onCheckedChange = { onExecuteIntent(TransactionEditIntent.SetExcludedFromTotals(it)) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepeatSection(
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
        val lastDate = plan.lastDate.fromDateToString("dd/MM/yyyy")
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
private fun Overlays(
    uiState: TransactionEditUiState,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    val date = form.date
    if (uiState.datePickerVisible && date != null) {
        DateDialog(
            date = date,
            minDate = uiState.earliestStart,
            maxDate = uiState.today.takeIf { uiState.isAdjustment },
            onConfirm = { onExecuteIntent(TransactionEditIntent.SetDate(it)) },
            onDismiss = { onExecuteIntent(TransactionEditIntent.SetDatePickerVisible(false)) },
        )
    }
    val dismiss = { onExecuteIntent(TransactionEditIntent.SetPicker(null)) }
    when (uiState.picker) {
        EntryPicker.Category -> AdaptiveSheet(
            title = stringResource(Res.string.tx_category),
            onDismiss = dismiss,
            actions = {
                Button(
                    modifier = Modifier.weight(1f),
                    text = stringResource(Res.string.tx_category_new),
                    variant = ButtonVariant.Secondary,
                    onClick = { onExecuteIntent(TransactionEditIntent.CreateCategory) },
                )
            },
        ) {
            Column(modifier = Modifier.heightIn(max = pickerMaxHeight).verticalScroll(rememberScrollState())) {
                uiState.categoriesOfFlow.forEach { category ->
                    PickerRow(
                        mark = { CategoryBadge(icon = category.icon) },
                        name = category.name,
                        selected = category.id == form.categoryId,
                        onClick = { onExecuteIntent(TransactionEditIntent.SelectCategory(category.id)) },
                    )
                }
            }
        }
        EntryPicker.Account, EntryPicker.From, EntryPicker.To -> {
            val selectedId = if (uiState.picker == EntryPicker.To) form.counterAccountId else form.accountId
            val title = when (uiState.picker) {
                EntryPicker.From -> Res.string.tx_account_picker_from
                EntryPicker.To -> Res.string.tx_account_picker_to
                else -> Res.string.tx_account_picker_title
            }
            AdaptiveSheet(title = stringResource(title), onDismiss = dismiss) {
                Column(modifier = Modifier.heightIn(max = pickerMaxHeight).verticalScroll(rememberScrollState())) {
                    uiState.pickableAccounts.forEach { account ->
                        PickerRow(
                            mark = { Sigla(text = account.sigla, imageUrl = uiState.logoUrl(account)) },
                            name = account.name,
                            detail = account.currency.takeIf { uiState.showsCurrencyInPicker },
                            selected = account.id == selectedId,
                            onClick = { onExecuteIntent(TransactionEditIntent.SelectAccount(account.id)) },
                        )
                    }
                }
            }
        }
        EntryPicker.Installments -> AdaptiveSheet(
            title = stringResource(Res.string.tx_installment_count),
            onDismiss = dismiss,
        ) {
            InstallmentOptions(uiState = uiState, onExecuteIntent = onExecuteIntent)
        }
        null -> Unit
    }
}

@Composable
private fun InstallmentOptions(
    uiState: TransactionEditUiState,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    val first = FinanceLimits.INSTALLMENTS_MIN
    val total = FinanceLimits.INSTALLMENTS_MAX - first + 1
    val selected = form.installmentCountValue
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = ((selected ?: first) - first - 1).coerceIn(0, total - 1),
    )
    val perInstallment = form.installmentMode == InstallmentAmountMode.PerInstallment
    val masked = LocalPrivacy.current && form.amount.prefilled
    val hiddenLabel = stringResource(DesignSystemRes.string.money_hidden)
    LazyColumn(modifier = Modifier.heightIn(max = pickerMaxHeight), state = listState) {
        items(total) { index ->
            val count = first + index
            val plan = (form.copy(installmentCount = count.toString()).installmentPlan() as? FinanceResult.Success)
                ?.value
            val cents = plan?.let { if (perInstallment) it.totalCents else it.parts.first() }
            var detail: String? = null
            var spoken = stringResource(Res.string.tx_installment_option_spoken_plain, count)
            if (cents != null) {
                val shown = if (masked) HIDDEN_AMOUNT else formatMoney(cents, uiState.currency)
                val said = when {
                    !perInstallment -> if (masked) hiddenLabel else shown
                    masked -> stringResource(Res.string.tx_installment_option_total_hidden)
                    else -> stringResource(Res.string.tx_installment_option_total, shown)
                }
                detail = if (perInstallment) stringResource(Res.string.tx_installment_option_total, shown) else shown
                spoken = stringResource(Res.string.tx_installment_option_spoken, count, said)
            }
            PickerRow(
                name = "$count$TIMES_SIGN",
                detail = detail,
                spoken = spoken,
                selected = count == selected,
                onClick = {
                    onExecuteIntent(TransactionEditIntent.SetInstallmentCount(count.toString()))
                    onExecuteIntent(TransactionEditIntent.SetPicker(null))
                },
            )
        }
    }
}

@Composable
private fun PickerRow(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    mark: (@Composable () -> Unit)? = null,
    detail: String? = null,
    spoken: String? = null,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .semantics { spoken?.let { contentDescription = it } }
                .defaultMinSize(minHeight = VelorTheme.sizing.controlLg)
                .padding(vertical = VelorTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            if (mark != null) Box(modifier = Modifier.clearAndSetSemantics {}) { mark() }
            val readerless = if (spoken != null) Modifier.clearAndSetSemantics {} else Modifier
            Text(modifier = Modifier.weight(1f).then(readerless), text = name, variant = TextVariant.BodyMedium)
            if (detail != null) {
                Text(
                    modifier = readerless,
                    text = detail,
                    variant = TextVariant.BodyMedium,
                    color = VelorTheme.colors.muted,
                )
            }
            if (selected) {
                Icon(
                    modifier = Modifier.size(VelorTheme.sizing.iconMd),
                    painter = painterResource(DesignSystemRes.drawable.ic_check),
                    contentDescription = null,
                )
            }
        }
        Divider()
    }
}

private val previewAccounts = listOf(
    AccountOption(id = "inter", name = "Inter", sigla = "IN", archived = false),
    AccountOption(id = "wise", name = "Wise", sigla = "WI", archived = false),
)

private val previewCategories = listOf(
    CategoryOption(id = "market", name = "Supermercado", flow = CategoryFlow.EXPENSE),
    CategoryOption(id = "home", name = "Moradia", flow = CategoryFlow.EXPENSE),
    CategoryOption(id = "car", name = "Carro", flow = CategoryFlow.EXPENSE),
)

private fun previewState(form: EntryForm) = TransactionEditUiState(
    status = EntryStatus.Ready,
    today = LocalDate(2026, 12, 19),
    keypadVisible = true,
    accounts = previewAccounts,
    categories = previewCategories,
    form = form.copy(date = LocalDate(2026, 12, 19)),
)

@Composable
@PreviewLightDark
private fun ExpenseKeypadPreview() {
    VelorTheme {
        TransactionEditScreen(
            uiState = previewState(
                EntryForm(
                    type = TransactionType.EXPENSE,
                    amount = AmountInput(magnitudeCents = 4_500),
                    accountId = "wise",
                    expenseCategoryId = "market",
                ),
            ),
        )
    }
}

@Composable
@PreviewLightDark
private fun TransferKeypadPreview() {
    VelorTheme {
        TransactionEditScreen(
            uiState = previewState(
                EntryForm(
                    type = TransactionType.TRANSFER,
                    amount = AmountInput(magnitudeCents = 54_000),
                    accountId = "inter",
                    counterAccountId = "wise",
                ),
            ),
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        TransactionEditScreen(
            uiState = TransactionEditUiState(
                status = EntryStatus.Ready,
                today = LocalDate(2026, 12, 19),
                keypadVisible = false,
            ),
        )
    }
}
