package app.velor.feature.transactions.presentation.ui.edit

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.amount.AmountKeypad
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.chip.Chip
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.field.Field
import app.velor.core.designsystem.component.field.FieldError
import app.velor.core.designsystem.component.form.FormCloseGuard
import app.velor.core.designsystem.component.list.ListRow
import app.velor.core.designsystem.component.list.SwitchRow
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.scaffold.HeaderSlot
import app.velor.core.designsystem.component.scaffold.rememberHeaderInScroll
import app.velor.core.designsystem.component.segmented.SegmentedControl
import app.velor.core.designsystem.component.category.drawable
import app.velor.core.designsystem.component.flow.color
import app.velor.core.designsystem.component.flow.icon
import app.velor.core.designsystem.component.segmented.SegmentedOption
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.designsystem.component.textfield.rememberSyncedTextFieldState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.then
import androidx.compose.ui.text.input.KeyboardCapitalization
import app.velor.core.designsystem.component.textfield.capitalizeFirstLetter
import app.velor.core.designsystem.component.textfield.textLimit
import app.velor.core.designsystem.resources.ic_check
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.resources.ic_close
import app.velor.core.designsystem.resources.ic_more
import app.velor.core.designsystem.resources.ic_recurrence
import app.velor.core.designsystem.resources.toast_unreadable_records
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.OccurrencePayment
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.AccountOption
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.CategoryOption
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.SaveIssue
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryForm
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryRepeat
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.QuickEntryMerge
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryField
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryStatus
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntentReceiver
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditUiEvent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditUiState
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.tx_close
import app.velor.feature.transactions.resources.tx_error_counter_unexpected
import app.velor.feature.transactions.resources.tx_error_currency_mismatch
import app.velor.feature.transactions.resources.tx_description
import app.velor.feature.transactions.resources.tx_description_expense
import app.velor.feature.transactions.resources.tx_description_income
import app.velor.feature.transactions.resources.tx_description_quick
import app.velor.feature.transactions.resources.tx_description_transfer
import app.velor.feature.transactions.resources.tx_error_generic
import app.velor.feature.transactions.resources.tx_error_load_text
import app.velor.feature.transactions.resources.tx_error_load_title
import app.velor.feature.transactions.resources.tx_future_pending
import app.velor.feature.transactions.resources.tx_more
import app.velor.feature.transactions.resources.tx_more_options
import app.velor.feature.transactions.resources.tx_no_accounts_action
import app.velor.feature.transactions.resources.tx_no_accounts_text
import app.velor.feature.transactions.resources.tx_no_accounts_title
import app.velor.feature.transactions.resources.tx_not_editable
import app.velor.feature.transactions.resources.tx_not_found
import app.velor.feature.transactions.resources.tx_out_of_calc
import app.velor.feature.transactions.resources.tx_out_of_calc_text
import app.velor.feature.transactions.resources.tx_repeat_installments
import app.velor.feature.transactions.resources.tx_repeat_monthly
import app.velor.feature.transactions.resources.tx_repeat_none
import app.velor.feature.transactions.resources.tx_save_changes
import app.velor.feature.transactions.resources.tx_save_expense
import app.velor.feature.transactions.resources.tx_save_income
import app.velor.feature.transactions.resources.tx_save_transfer
import app.velor.feature.transactions.resources.series_edit_only_this
import app.velor.feature.transactions.resources.series_edit_this_and_next
import app.velor.feature.transactions.resources.tx_adjustment_title
import app.velor.feature.transactions.resources.tx_error_future_settlement
import app.velor.feature.transactions.resources.tx_error_amount_too_large
import app.velor.feature.transactions.resources.tx_error_nothing_pending
import app.velor.feature.transactions.resources.tx_series_title_installment
import app.velor.feature.transactions.resources.tx_series_title_monthly
import app.velor.feature.transactions.resources.tx_series_differs
import app.velor.feature.transactions.resources.tx_series_paid_on_creation
import app.velor.feature.transactions.resources.tx_series_to_statement
import app.velor.feature.transactions.resources.tx_title_edit
import app.velor.feature.transactions.resources.tx_title_new
import app.velor.feature.transactions.resources.tx_transfer_needs_two
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource
import app.velor.core.ui.resources.try_again
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.ui.resources.Res as UiRes

private val iconsMinWidth = VelorTheme.sizing.maxWidthForm / 4 * 3
internal const val ICON_FONT_SCALE_LIMIT = 1.3f
internal const val TIMES_SIGN = "\u00D7"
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
    val typingQuick = imeOpen && (quickPreview != null || uiState.quick.repeats.isNotEmpty())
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
        { ContentContainer(maxWidth = VelorTheme.sizing.maxWidthContent, header = header) }
    }
    AppScaffold(topBar = topBar) {
        ContentContainer(modifier = Modifier.fillMaxSize().imePadding(), maxWidth = VelorTheme.sizing.maxWidthContent) {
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
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                inputTransformation = textLimit(FinanceLimits.DESCRIPTION_MAX_LENGTH).then(capitalizeFirstLetter()),
            )
        }
        if (uiState.quick.repeats.isNotEmpty()) {
            RepeatEntryCards(uiState = uiState, entries = uiState.quick.repeats, onExecuteIntent = onExecuteIntent)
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
                        SaveIssue.UnreadableRecords -> DesignSystemRes.string.toast_unreadable_records
                        null -> Res.string.tx_error_generic
                    },
                ),
            )
        }
    }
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
