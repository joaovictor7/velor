package app.velor.feature.transactions.presentation.ui.edit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.common.extension.fromDateToString
import app.velor.core.designsystem.component.amount.AmountEntry
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.chip.Chip
import app.velor.core.designsystem.component.dialog.DateDialog
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.field.Field
import app.velor.core.designsystem.component.field.FieldError
import app.velor.core.designsystem.component.form.FormCloseGuard
import app.velor.core.designsystem.component.list.ListRow
import app.velor.core.designsystem.component.list.SwitchRow
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.scaffold.rememberHeaderInScroll
import app.velor.core.designsystem.component.segmented.SegmentedControl
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.designsystem.component.textfield.rememberSyncedTextFieldState
import app.velor.core.designsystem.component.textfield.textLimit
import app.velor.core.designsystem.resources.ic_check
import app.velor.core.designsystem.resources.ic_close
import app.velor.core.designsystem.resources.ic_exchange_medium
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.formatBrl
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.AccountOption
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryField
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryPicker
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryStatus
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntentReceiver
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditUiEvent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditUiState
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.tx_account
import app.velor.feature.transactions.resources.tx_account_from
import app.velor.feature.transactions.resources.tx_account_error
import app.velor.feature.transactions.resources.tx_account_picker_from
import app.velor.feature.transactions.resources.tx_account_picker_title
import app.velor.feature.transactions.resources.tx_account_picker_to
import app.velor.feature.transactions.resources.tx_account_swap
import app.velor.feature.transactions.resources.tx_account_to
import app.velor.feature.transactions.resources.tx_amount_edit
import app.velor.feature.transactions.resources.tx_amount_error
import app.velor.feature.transactions.resources.tx_amount_expense
import app.velor.feature.transactions.resources.tx_amount_income
import app.velor.feature.transactions.resources.tx_amount_transfer
import app.velor.feature.transactions.resources.tx_category
import app.velor.feature.transactions.resources.tx_category_choose
import app.velor.feature.transactions.resources.tx_category_error
import app.velor.feature.transactions.resources.tx_category_new
import app.velor.feature.transactions.resources.tx_close
import app.velor.feature.transactions.resources.tx_continue
import app.velor.feature.transactions.resources.tx_counter_error
import app.velor.feature.transactions.resources.tx_date
import app.velor.feature.transactions.resources.tx_date_other
import app.velor.feature.transactions.resources.tx_date_today
import app.velor.feature.transactions.resources.tx_date_yesterday
import app.velor.feature.transactions.resources.tx_description
import app.velor.feature.transactions.resources.tx_description_expense
import app.velor.feature.transactions.resources.tx_description_income
import app.velor.feature.transactions.resources.tx_description_transfer
import app.velor.feature.transactions.resources.tx_error_generic
import app.velor.feature.transactions.resources.tx_error_load_text
import app.velor.feature.transactions.resources.tx_error_load_title
import app.velor.feature.transactions.resources.tx_future_pending
import app.velor.feature.transactions.resources.tx_no_accounts_action
import app.velor.feature.transactions.resources.tx_no_accounts_text
import app.velor.feature.transactions.resources.tx_no_accounts_title
import app.velor.feature.transactions.resources.tx_not_editable
import app.velor.feature.transactions.resources.tx_not_found
import app.velor.feature.transactions.resources.tx_save
import app.velor.feature.transactions.resources.tx_settled_expense
import app.velor.feature.transactions.resources.tx_settled_income
import app.velor.feature.transactions.resources.tx_settled_transfer
import app.velor.feature.transactions.resources.tx_title_edit
import app.velor.feature.transactions.resources.tx_title_new
import app.velor.feature.transactions.resources.tx_transfer_needs_two
import app.velor.feature.transactions.resources.tx_type_expense
import app.velor.feature.transactions.resources.tx_type_income
import app.velor.feature.transactions.resources.tx_type_transfer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.ui.resources.Res as UiRes
import app.velor.core.ui.resources.try_again

private val contentMaxWidth = VelorTheme.sizing.maxWidthContent
private val pickerMaxHeight = VelorTheme.sizing.maxHeightList
private val compactHeightLimit = VelorTheme.sizing.maxHeightList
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
    val compactHeight = LocalWindowInfo.current.containerSize.height < with(LocalDensity.current) {
        compactHeightLimit.toPx()
    }
    val focusManager = LocalFocusManager.current
    val saveButton: @Composable () -> Unit = {
        if (uiState.keypadVisible) {
            Button(
                modifier = Modifier.fillMaxWidth().padding(vertical = VelorTheme.spacing.sm),
                text = stringResource(Res.string.tx_continue),
                onClick = { onExecuteIntent(TransactionEditIntent.ContinueFromAmount) },
            )
        } else {
            Button(
                modifier = Modifier.fillMaxWidth().padding(vertical = VelorTheme.spacing.sm),
                text = stringResource(Res.string.tx_save),
                enabled = !uiState.transferBlocked,
                loading = uiState.saving,
                onClick = {
                    focusManager.clearFocus()
                    onExecuteIntent(TransactionEditIntent.Save)
                },
            )
        }
    }
    val headerInScroll = rememberHeaderInScroll()
    val header: @Composable () -> Unit = {
        EntryHeader(uiState = uiState, ready = ready, compact = compactHeight, onExecuteIntent = onExecuteIntent)
    }
    AppScaffold(
        topBar = { if (!headerInScroll) ContentContainer(maxWidth = contentMaxWidth) { header() } },
    ) {
        ContentContainer(modifier = Modifier.fillMaxSize().imePadding(), maxWidth = contentMaxWidth) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.weight(1f, fill = true).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
                ) {
                    if (headerInScroll) header()
                    when (uiState.status) {
                        EntryStatus.Loading -> Unit
                        EntryStatus.Ready -> EntryBody(uiState = uiState, onExecuteIntent = onExecuteIntent)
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
                if (ready && !compactHeight) saveButton()
            }
        }
    }
    if (ready) Overlays(uiState = uiState, onExecuteIntent = onExecuteIntent)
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
        val labels = listOf(
            stringResource(Res.string.tx_type_expense),
            stringResource(Res.string.tx_type_income),
            stringResource(Res.string.tx_type_transfer),
        )
        SegmentedControl(
            modifier = modifier,
            options = labels,
            selectedIndex = entryTypes.indexOf(uiState.form.type),
            enabled = !uiState.saving,
            onSelect = { onExecuteIntent(TransactionEditIntent.SetType(entryTypes[it])) },
        )
    }
    val title: @Composable () -> Unit = {
        Text(
            text = stringResource(if (uiState.isNew) Res.string.tx_title_new else Res.string.tx_title_edit),
            variant = TextVariant.Title,
        )
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = VelorTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            close()
            if (compact && ready) types(Modifier.weight(1f)) else title()
        }
        if (!compact && ready) types(Modifier.fillMaxWidth())
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryBody(
    uiState: TransactionEditUiState,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    val colors = VelorTheme.colors
    val transfer = form.type == TransactionType.TRANSFER
    val amountLabel = stringResource(
        when (form.type) {
            TransactionType.INCOME -> Res.string.tx_amount_income
            TransactionType.TRANSFER -> Res.string.tx_amount_transfer
            else -> Res.string.tx_amount_expense
        },
    )
    val errorScroll = remember { EntryField.entries.associateWith { BringIntoViewRequester() } }
    LaunchedEffect(uiState.errorFocus) {
        uiState.errorFocus?.let { errorScroll.getValue(it.field).bringIntoView() }
    }
    Column(
        modifier = Modifier.padding(top = VelorTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            Text(text = amountLabel, variant = TextVariant.Kicker)
            if (uiState.keypadVisible) {
                AmountEntry(
                    amount = form.amount,
                    signed = false,
                    onKey = { onExecuteIntent(TransactionEditIntent.PressAmountKey(it)) },
                )
            } else {
                val valueModifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = stringResource(Res.string.tx_amount_edit), role = Role.Button) {
                        onExecuteIntent(TransactionEditIntent.SetKeypadVisible(true))
                    }
                if (form.amount.prefilled) {
                    MoneyText(
                        modifier = valueModifier,
                        cents = form.amount.magnitudeCents,
                        variant = TextVariant.AmountLarge,
                    )
                } else {
                    Text(
                        modifier = valueModifier,
                        text = formatBrl(form.amount.magnitudeCents),
                        variant = TextVariant.AmountLarge,
                        maxLines = 1,
                        shrinkToFit = true,
                    )
                }
            }
            if (uiState.amountError) {
                FieldError(
                    modifier = Modifier.bringIntoViewRequester(errorScroll.getValue(EntryField.Amount)),
                    text = stringResource(Res.string.tx_amount_error),
                )
            }
        }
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
                    when (form.type) {
                        TransactionType.INCOME -> Res.string.tx_description_income
                        TransactionType.TRANSFER -> Res.string.tx_description_transfer
                        else -> Res.string.tx_description_expense
                    },
                ),
                inputTransformation = textLimit(FinanceLimits.DESCRIPTION_MAX_LENGTH),
            )
        }
        if (!uiState.keypadVisible) {
            DateField(uiState = uiState, onExecuteIntent = onExecuteIntent)
            Column {
                Divider()
                if (transfer) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            AccountRow(Res.string.tx_account_from, uiState.account(form.accountId)) {
                                onExecuteIntent(TransactionEditIntent.SetPicker(EntryPicker.From))
                            }
                            AccountRow(Res.string.tx_account_to, uiState.account(form.counterAccountId)) {
                                onExecuteIntent(TransactionEditIntent.SetPicker(EntryPicker.To))
                            }
                        }
                        if (form.accountId != null && form.counterAccountId != null) {
                            val swapLabel = stringResource(Res.string.tx_account_swap)
                            IconButton(onClick = { onExecuteIntent(TransactionEditIntent.SwapAccounts) }) {
                                Icon(
                                    modifier = Modifier.size(VelorTheme.sizing.iconMd),
                                    painter = painterResource(DesignSystemRes.drawable.ic_exchange_medium),
                                    contentDescription = swapLabel,
                                )
                            }
                        }
                    }
                    if (uiState.counterError) {
                        FieldError(
                            modifier = Modifier.bringIntoViewRequester(errorScroll.getValue(EntryField.Counter)),
                            text = stringResource(Res.string.tx_counter_error),
                        )
                    }
                } else {
                    ListRow(
                        title = stringResource(Res.string.tx_category),
                        onClick = { onExecuteIntent(TransactionEditIntent.SetPicker(EntryPicker.Category)) },
                        trailing = {
                            val category = uiState.selectedCategory
                            if (category == null) {
                                Text(
                                    text = stringResource(Res.string.tx_category_choose),
                                    variant = TextVariant.BodySmall,
                                    color = colors.muted,
                                )
                            } else {
                                SiglaValue(sigla = category.sigla, name = category.name)
                            }
                        },
                    )
                    if (uiState.categoryError) {
                        FieldError(
                            modifier = Modifier.bringIntoViewRequester(errorScroll.getValue(EntryField.Category)),
                            text = stringResource(Res.string.tx_category_error),
                        )
                    }
                    AccountRow(Res.string.tx_account, uiState.account(form.accountId)) {
                        onExecuteIntent(TransactionEditIntent.SetPicker(EntryPicker.Account))
                    }
                }
                if (uiState.accountError) {
                    FieldError(
                        modifier = Modifier.bringIntoViewRequester(errorScroll.getValue(EntryField.Account)),
                        text = stringResource(Res.string.tx_account_error),
                    )
                }
                if (uiState.canSettle) {
                    SwitchRow(
                        title = stringResource(
                            when (form.type) {
                                TransactionType.INCOME -> Res.string.tx_settled_income
                                TransactionType.TRANSFER -> Res.string.tx_settled_transfer
                                else -> Res.string.tx_settled_expense
                            },
                        ),
                        checked = form.settled,
                        onCheckedChange = { onExecuteIntent(TransactionEditIntent.SetSettled(it)) },
                    )
                }
            }
            if (transfer && uiState.transferBlocked) {
                Text(
                    text = stringResource(Res.string.tx_transfer_needs_two),
                    variant = TextVariant.BodySmall,
                    color = colors.muted,
                )
            }
            if (!uiState.canSettle) {
                Text(
                    text = stringResource(Res.string.tx_future_pending),
                    variant = TextVariant.BodySmall,
                    color = colors.muted,
                )
            }
        }
        if (uiState.saveFailed) {
            FieldError(
                modifier = Modifier.bringIntoViewRequester(errorScroll.getValue(EntryField.Generic)),
                text = stringResource(Res.string.tx_error_generic),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DateField(
    uiState: TransactionEditUiState,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val today = uiState.today ?: return
    val date = uiState.form.date ?: return
    val yesterday: LocalDate = today.minus(1, DateTimeUnit.DAY)
    val custom = date != today && date != yesterday
    Field(label = stringResource(Res.string.tx_date)) { fieldModifier ->
        FlowRow(
            modifier = fieldModifier,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            Chip(
                text = stringResource(Res.string.tx_date_today),
                selected = date == today,
                onClick = { onExecuteIntent(TransactionEditIntent.SetDate(today)) },
            )
            Chip(
                text = stringResource(Res.string.tx_date_yesterday),
                selected = date == yesterday,
                onClick = { onExecuteIntent(TransactionEditIntent.SetDate(yesterday)) },
            )
            Chip(
                text = if (custom) date.fromDateToString("dd/MM/yyyy") else stringResource(Res.string.tx_date_other),
                selected = custom,
                onClick = { onExecuteIntent(TransactionEditIntent.SetDatePickerVisible(true)) },
            )
        }
    }
}

@Composable
private fun AccountRow(title: StringResource, account: AccountOption?, onClick: () -> Unit) {
    ListRow(
        title = stringResource(title),
        onClick = onClick,
        trailing = {
            if (account == null) {
                Text(
                    text = stringResource(Res.string.tx_category_choose),
                    variant = TextVariant.BodySmall,
                    color = VelorTheme.colors.muted,
                )
            } else {
                SiglaValue(sigla = account.sigla, name = account.name)
            }
        },
    )
}

@Composable
private fun SiglaValue(sigla: String, name: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        Sigla(text = sigla)
        Text(text = name, variant = TextVariant.BodyMedium, maxLines = 1)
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
                        sigla = category.sigla,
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
                    uiState.selectableAccounts.forEach { account ->
                        PickerRow(
                            sigla = account.sigla,
                            name = account.name,
                            selected = account.id == selectedId,
                            onClick = { onExecuteIntent(TransactionEditIntent.SelectAccount(account.id)) },
                        )
                    }
                }
            }
        }
        null -> Unit
    }
}

@Composable
private fun PickerRow(sigla: String, name: String, selected: Boolean, onClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .defaultMinSize(minHeight = VelorTheme.sizing.controlLg)
                .padding(vertical = VelorTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            Box(modifier = Modifier.clearAndSetSemantics {}) { Sigla(text = sigla) }
            Text(modifier = Modifier.weight(1f), text = name, variant = TextVariant.BodyMedium)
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
