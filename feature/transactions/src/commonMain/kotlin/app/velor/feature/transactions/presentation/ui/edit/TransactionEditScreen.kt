package app.velor.feature.transactions.presentation.ui.edit

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.extension.escapeGoesBack
import app.velor.core.designsystem.component.skeleton.CategoryTileRowSkeleton
import app.velor.core.designsystem.component.skeleton.SkeletonBox
import app.velor.feature.transactions.presentation.ui.series.onlyNextTitle
import app.velor.feature.transactions.resources.tx_series_title_yearly
import app.velor.core.domain.finance.model.SeriesKind
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.field.Field
import app.velor.core.designsystem.component.field.FieldError
import app.velor.core.designsystem.component.form.FormCloseGuard
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.scaffold.HeaderSlot
import app.velor.core.designsystem.component.scaffold.rememberHeaderInScroll
import app.velor.core.designsystem.component.segmented.SegmentedControl
import app.velor.core.designsystem.component.flow.color
import app.velor.core.designsystem.component.flow.icon
import app.velor.core.designsystem.component.segmented.SegmentedOption
import app.velor.core.designsystem.component.skeleton.Skeleton
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.designsystem.component.textfield.rememberSyncedTextFieldState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.then
import androidx.compose.ui.text.input.KeyboardCapitalization
import app.velor.core.designsystem.component.textfield.capitalizeFirstLetter
import app.velor.core.designsystem.component.textfield.textLimit
import app.velor.core.designsystem.resources.ic_close
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.transactions.domain.quickentry.RepeatableEntry
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.AccountOption
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.CategoryOption
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.SaveIssue
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryForm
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
import app.velor.feature.transactions.resources.tx_no_accounts_action
import app.velor.feature.transactions.resources.tx_no_accounts_text
import app.velor.feature.transactions.resources.tx_no_accounts_title
import app.velor.feature.transactions.resources.tx_not_editable
import app.velor.feature.transactions.resources.tx_not_found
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
import app.velor.feature.transactions.resources.tx_series_to_statement
import app.velor.feature.transactions.resources.tx_title_edit
import app.velor.feature.transactions.resources.tx_title_new
import app.velor.feature.transactions.resources.tx_transfer_needs_two
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource
import app.velor.core.ui.resources.try_again
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.ui.resources.Res as UiRes
import app.velor.core.designsystem.component.header.FormHeader

private val iconsMinWidth = VelorTheme.sizing.maxWidthForm / 4 * 3
internal const val ICON_FONT_SCALE_LIMIT = 1.3f
internal const val TIMES_SIGN = "\u00D7"
private val amountSkeletonWidth = 208.dp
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
    val focusManager = LocalFocusManager.current
    val quickPreview = uiState.quickPreview
    val repeatSuggestions = uiState.repeatSuggestions
    val flow = uiState.amountFlow()
    val amountFocus = remember { FocusRequester() }
    val descriptionFocus = remember { FocusRequester() }
    val sheetOpen = uiState.picker != null || uiState.optionsOpen || uiState.datePickerVisible
    LaunchedEffect(sheetOpen) { if (sheetOpen) focusManager.clearFocus() }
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
    val errorScroll = remember { EntryField.entries.associateWith { BringIntoViewRequester() } }
    LaunchedEffect(uiState.errorFocus) {
        uiState.errorFocus?.let {
            focusManager.clearFocus()
            errorScroll.getValue(it.field).bringIntoView()
        }
    }
    val shortWithKeyboard = rememberHeaderInScroll()
    val typeInHeader = shortWithKeyboard || LocalWindowWidthClass.current == WindowWidthClass.Compact
    val screenTitle = uiState.headerTitle()
    val hasTypeRow = uiState.series == null && !uiState.isAdjustment &&
        (ready || uiState.status == EntryStatus.Loading)
    val typeRow: @Composable (Modifier) -> Unit = { modifier ->
        EntryTypeRow(modifier = modifier, uiState = uiState, ready = ready, onExecuteIntent = onExecuteIntent)
    }
    val header: @Composable () -> Unit = {
        EntryHeader(
            uiState = uiState,
            typeRow = typeRow.takeIf { typeInHeader && hasTypeRow },
            onExecuteIntent = onExecuteIntent,
        )
    }
    val screenScroll = rememberScrollState()
    val bodyScroll = rememberScrollState()
    AppScaffold(
        modifier = Modifier.semantics { paneTitle = screenTitle },
        topBar = {
            if (!shortWithKeyboard) ContentContainer(maxWidth = VelorTheme.sizing.maxWidthContent, header = header)
        },
    ) {
        ContentContainer(modifier = Modifier.fillMaxSize().imePadding(), maxWidth = VelorTheme.sizing.maxWidthContent) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (shortWithKeyboard) Modifier.verticalScroll(screenScroll) else Modifier),
            ) {
                if (shortWithKeyboard) HeaderSlot(header)
                Column(
                    modifier = Modifier.escapeGoesBack().then(
                        if (shortWithKeyboard) {
                            Modifier
                        } else {
                            Modifier.weight(1f, fill = true).verticalScroll(bodyScroll)
                        },
                    ),
                    verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
                ) {
                    if (!typeInHeader && hasTypeRow) typeRow(Modifier.fillMaxWidth())
                    if (ready) {
                        AmountSection(
                            uiState = uiState,
                            requester = errorScroll.getValue(EntryField.Amount),
                            focusRequester = amountFocus,
                            descriptionFocus = descriptionFocus,
                            onExecuteIntent = onExecuteIntent,
                        )
                    }
                    when (uiState.status) {
                        EntryStatus.Loading -> Skeleton(
                            loading = true,
                            placeholder = {
                                EntrySkeleton(
                                    transfer = uiState.typeKnownOnOpen &&
                                        uiState.form.type == TransactionType.TRANSFER,
                                )
                            },
                            content = {},
                        )
                        EntryStatus.Ready -> EntryBody(
                            uiState = uiState,
                            quickPreview = quickPreview,
                            repeatSuggestions = repeatSuggestions,
                            errorScroll = errorScroll,
                            descriptionFocus = descriptionFocus,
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
                }
                if (uiState.status == EntryStatus.Loading) EntryBottomSkeleton()
                if (ready) saveButton()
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
        info?.stored?.kind == SeriesKind.YEARLY -> stringResource(Res.string.tx_series_title_yearly)
        info != null -> stringResource(Res.string.tx_series_title_monthly)
        isAdjustment -> stringResource(Res.string.tx_adjustment_title)
        else -> stringResource(if (isNew) Res.string.tx_title_new else Res.string.tx_title_edit)
    }
}

@Composable
private fun EntryHeader(
    uiState: TransactionEditUiState,
    typeRow: (@Composable (Modifier) -> Unit)?,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val series = uiState.series
    if (series != null || uiState.isAdjustment) {
        FormHeader(
            title = uiState.headerTitle(),
            subtitle = series?.let {
                when {
                    it.thisOnly -> stringResource(Res.string.series_edit_only_this)
                    it.keepsTarget -> onlyNextTitle(it.nextCount)
                    else -> stringResource(Res.string.series_edit_this_and_next)
                }
            },
            onClose = { onExecuteIntent(TransactionEditIntent.RequestClose) },
        )
        return
    }
    val closeLabel = stringResource(Res.string.tx_close)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        IconButton(onClick = { onExecuteIntent(TransactionEditIntent.RequestClose) }) {
            Icon(
                modifier = Modifier.size(VelorTheme.sizing.iconMd),
                painter = painterResource(DesignSystemRes.drawable.ic_close),
                contentDescription = closeLabel,
            )
        }
        if (typeRow != null) {
            typeRow(Modifier.weight(1f))
        } else {
            Text(text = uiState.headerTitle(), variant = TextVariant.Title)
        }
    }
}

@Composable
private fun EntryTypeRow(
    modifier: Modifier,
    uiState: TransactionEditUiState,
    ready: Boolean,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    if (uiState.status == EntryStatus.Loading && !uiState.typeKnownOnOpen) {
        SkeletonBox(
            modifier = modifier,
            height = VelorTheme.sizing.controlMd,
            shape = RoundedCornerShape(VelorTheme.radius.large),
        )
        return
    }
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
            enabled = ready && !uiState.saving,
            onSelect = { onExecuteIntent(TransactionEditIntent.SetType(entryTypes[it])) },
        )
    }
}

@Composable
private fun EntrySkeleton(transfer: Boolean) {
    val fieldShape = RoundedCornerShape(VelorTheme.radius.large)
    val field: @Composable (Modifier) -> Unit = { modifier ->
        SkeletonBox(modifier = modifier, height = VelorTheme.sizing.controlMd, shape = fieldShape)
    }
    val amountHeight = with(LocalDensity.current) { VelorTheme.typography.amountLarge.lineHeight.toDp() }
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
        Box(modifier = Modifier.fillMaxWidth().height(amountHeight), contentAlignment = Alignment.Center) {
            SkeletonBox(width = amountSkeletonWidth, height = VelorTheme.spacing.xl)
        }
        if (!transfer) CategoryTileRowSkeleton()
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            FieldPair(stacked = dateFieldStacked(), first = field, second = field)
        }
        field(Modifier)
        Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            field(Modifier.weight(1f))
            field(Modifier.weight(1f))
        }
    }
}

@Composable
private fun EntryBottomSkeleton() {
    SkeletonBox(
        modifier = Modifier.padding(vertical = VelorTheme.spacing.sm),
        height = VelorTheme.sizing.controlMd,
        shape = RoundedCornerShape(VelorTheme.radius.large),
    )
}

@Composable
private fun EntryBody(
    uiState: TransactionEditUiState,
    quickPreview: QuickEntryMerge?,
    repeatSuggestions: List<RepeatableEntry>,
    errorScroll: Map<EntryField, BringIntoViewRequester>,
    descriptionFocus: FocusRequester,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    val colors = VelorTheme.colors
    val transfer = form.type == TransactionType.TRANSFER
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
        if (uiState.series?.differsFromSeries == true) {
            Text(
                text = stringResource(Res.string.tx_series_differs),
                variant = TextVariant.BodySmall,
                color = colors.muted,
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
            onExecuteIntent = onExecuteIntent,
        )
        val descriptionState = rememberSyncedTextFieldState(form.description) {
            onExecuteIntent(TransactionEditIntent.SetDescription(it))
        }
        val expanded = LocalWindowWidthClass.current == WindowWidthClass.Expanded
        Field(label = stringResource(Res.string.tx_description), showLabel = false) { fieldModifier ->
            TextField(
                modifier = fieldModifier.fillMaxWidth().focusRequester(descriptionFocus),
                state = descriptionState,
                placeholderText = stringResource(
                    when {
                        form.type == TransactionType.INCOME -> Res.string.tx_description_income
                        form.type == TransactionType.TRANSFER -> Res.string.tx_description_transfer
                        uiState.quick.enabled -> Res.string.tx_description_quick
                        else -> Res.string.tx_description_expense
                    },
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = if (expanded) ImeAction.Go else ImeAction.Default,
                ),
                onKeyboardAction = if (expanded) {
                    KeyboardActionHandler {
                        if (!uiState.saving) {
                            val typed = descriptionState.text.toString()
                            onExecuteIntent(TransactionEditIntent.SubmitDescription(typed))
                        }
                    }
                } else {
                    null
                },
                inputTransformation = textLimit(FinanceLimits.DESCRIPTION_MAX_LENGTH).then(capitalizeFirstLetter()),
            )
        }
        if (repeatSuggestions.isNotEmpty()) {
            RepeatEntryCards(
                uiState = uiState,
                entries = repeatSuggestions,
                descriptionFocus = descriptionFocus,
                onExecuteIntent = onExecuteIntent,
            )
        }
        if (quickPreview != null) {
            QuickEntryCard(
                uiState = uiState,
                preview = quickPreview,
                descriptionFocus = descriptionFocus,
                onExecuteIntent = onExecuteIntent,
            )
        }
        EntryOptionsRow(uiState = uiState, onExecuteIntent = onExecuteIntent)
        SeriesSummary(uiState = uiState)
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
        if (transfer && uiState.transferBlocked) {
            Text(
                text = stringResource(Res.string.tx_transfer_needs_two),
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
    accounts = previewAccounts,
    categories = previewCategories,
    form = form.copy(date = LocalDate(2026, 12, 19)),
)

@Composable
@PreviewLightDark
private fun ExpensePreview() {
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
private fun TransferPreview() {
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
            ),
        )
    }
}

@Composable
@PreviewLightDark
private fun LoadingPreview() {
    VelorTheme {
        TransactionEditScreen(uiState = TransactionEditUiState(typeKnownOnOpen = true))
    }
}
