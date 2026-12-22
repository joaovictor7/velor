package app.velor.feature.accounts.presentation.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.amount.AmountEntry
import app.velor.core.designsystem.component.account.icon
import app.velor.core.designsystem.component.account.label
import app.velor.core.designsystem.component.bank.BankTileGrid
import app.velor.core.designsystem.component.bank.BankTileItem
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.dialog.ConfirmDialog
import app.velor.core.designsystem.resources.ic_archive
import app.velor.core.designsystem.resources.ic_search
import app.velor.core.designsystem.resources.ic_trash
import app.velor.core.designsystem.component.amount.AmountValueField
import app.velor.core.designsystem.component.currency.CurrencyField
import app.velor.core.designsystem.component.currency.CurrencyList
import app.velor.core.designsystem.component.currency.CurrencyLockedNote
import app.velor.core.designsystem.resources.ic_account_checking
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.resources.ic_house_filled
import app.velor.core.designsystem.resources.ic_invoice
import app.velor.core.domain.finance.rule.suggestedSigla
import app.velor.core.designsystem.component.field.NameSiglaFields
import app.velor.core.designsystem.component.form.FormScaffold
import app.velor.core.designsystem.component.chip.Chip
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.list.ListRow
import app.velor.core.designsystem.component.list.SwitchRow
import app.velor.core.designsystem.component.statement.ClosingDayPicker
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.textfield.SearchField
import app.velor.core.designsystem.component.textfield.rememberSyncedTextFieldState
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.component.field.Field
import app.velor.core.designsystem.component.field.FieldError
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Institution
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.accounts.presentation.ui.edit.viewmodel.AccountEditIntent
import app.velor.feature.accounts.presentation.ui.edit.viewmodel.AccountEditIntentReceiver
import app.velor.feature.accounts.presentation.ui.edit.viewmodel.AccountEditUiState
import app.velor.feature.accounts.presentation.ui.edit.viewmodel.AccountForm
import app.velor.feature.accounts.resources.Res
import app.velor.feature.accounts.resources.account_archive
import app.velor.feature.accounts.resources.account_delete
import app.velor.feature.accounts.resources.account_delete_confirm
import app.velor.feature.accounts.resources.account_delete_text
import app.velor.feature.accounts.resources.account_delete_title
import app.velor.feature.accounts.resources.account_not_found
import app.velor.feature.accounts.resources.account_unarchive
import app.velor.feature.accounts.resources.edit_currency
import app.velor.feature.accounts.resources.edit_currency_sheet_title
import app.velor.feature.accounts.resources.edit_error_generic
import app.velor.feature.accounts.resources.edit_include_total_text
import app.velor.feature.accounts.resources.edit_include_total_title
import app.velor.feature.accounts.resources.edit_institution
import app.velor.feature.accounts.resources.edit_institution_hint
import app.velor.feature.accounts.resources.edit_institution_hint_none
import app.velor.feature.accounts.resources.edit_institution_more
import app.velor.feature.accounts.resources.edit_institution_no_results
import app.velor.feature.accounts.resources.edit_institution_other
import app.velor.feature.accounts.resources.edit_institution_picker_title
import app.velor.feature.accounts.resources.edit_institution_search
import app.velor.feature.accounts.resources.edit_institution_search_tile
import app.velor.feature.accounts.resources.edit_institution_use_typed
import app.velor.feature.accounts.resources.edit_kind
import app.velor.feature.accounts.resources.edit_name_placeholder
import app.velor.feature.accounts.resources.edit_opening_balance
import app.velor.feature.accounts.resources.edit_statement_hint_day
import app.velor.feature.accounts.resources.edit_statement_hint_legacy
import app.velor.feature.accounts.resources.edit_statement_hint_none
import app.velor.feature.accounts.resources.edit_statement_title
import app.velor.feature.accounts.resources.edit_statement_turns_off
import app.velor.feature.accounts.resources.edit_statement_turns_on
import app.velor.feature.accounts.resources.edit_statement_value_day
import app.velor.feature.accounts.resources.edit_statement_value_none
import app.velor.feature.accounts.resources.edit_title_edit
import app.velor.feature.accounts.resources.edit_title_new
import app.velor.feature.accounts.resources.edit_warning_settle_turns_off
import app.velor.feature.accounts.resources.edit_warning_sigla_taken
import app.velor.feature.accounts.resources.accounts_error_text
import app.velor.feature.accounts.resources.accounts_error_title
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.ui.resources.Res as UiRes
import app.velor.core.ui.resources.cancel
import app.velor.core.ui.resources.ok
import app.velor.core.ui.resources.try_again

private val pickerMaxHeight = VelorTheme.sizing.maxHeightList
private const val BALANCE_WEIGHT = 1.5f
private const val STACK_FONT_SCALE = 1.3f

@Composable
internal fun AccountEditScreen(
    uiState: AccountEditUiState,
    onExecuteIntent: (Intent<AccountEditIntentReceiver>) -> Unit = {},
    onBack: () -> Unit = {},
    onDeleted: () -> Unit = {},
) {
    LaunchedEffect(uiState.deleted) { if (uiState.deleted) onDeleted() }
    FormScaffold(
        title = stringResource(if (uiState.isNew) Res.string.edit_title_new else Res.string.edit_title_edit),
        status = uiState.formStatus,
        dirty = uiState.dirty,
        busy = uiState.busy,
        saveEnabled = !uiState.busy,
        showSave = uiState.loaded && !uiState.notFound && !uiState.loadFailed,
        onSave = { onExecuteIntent(AccountEditIntent.Save) },
        onRequestClose = { onExecuteIntent(AccountEditIntent.RequestClose) },
        onKeepEditing = { onExecuteIntent(AccountEditIntent.KeepEditing) },
        onDiscard = { onExecuteIntent(AccountEditIntent.Discard) },
        onClosed = onBack,
    ) {
        when {
            !uiState.loaded -> Unit
            uiState.loadFailed -> EmptyState(
                title = stringResource(Res.string.accounts_error_title),
                text = stringResource(Res.string.accounts_error_text),
                action = {
                    Button(
                        text = stringResource(UiRes.string.try_again),
                        onClick = { onExecuteIntent(AccountEditIntent.Retry) },
                    )
                },
            )
            uiState.notFound -> EmptyState(title = stringResource(Res.string.account_not_found))
            else -> EditForm(uiState = uiState, onExecuteIntent = onExecuteIntent)
        }
    }
    EditOverlays(uiState = uiState, onExecuteIntent = onExecuteIntent)
}

@Composable
private fun EditOverlays(
    uiState: AccountEditUiState,
    onExecuteIntent: (Intent<AccountEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    if (uiState.balanceSheetVisible) {
        AdaptiveSheet(
            title = stringResource(Res.string.edit_opening_balance),
            onDismiss = { onExecuteIntent(AccountEditIntent.SetBalanceSheetVisible(false)) },
            actions = {
                Button(
                    modifier = Modifier.weight(1f),
                    text = stringResource(UiRes.string.ok),
                    onClick = { onExecuteIntent(AccountEditIntent.SetBalanceSheetVisible(false)) },
                )
            },
        ) {
            AmountEntry(
                amount = AmountInput(
                    magnitudeCents = form.balanceMagnitudeCents,
                    negative = form.balanceNegative,
                    prefilled = uiState.balancePrefilled,
                    signChosen = uiState.balanceSignChosen,
                ),
                currencyCode = form.currency,
                onKey = { onExecuteIntent(AccountEditIntent.PressBalanceKey(it)) },
            )
        }
    }
    if (uiState.currencySheetVisible) {
        AdaptiveSheet(
            title = stringResource(Res.string.edit_currency_sheet_title),
            onDismiss = { onExecuteIntent(AccountEditIntent.SetCurrencySheetVisible(false)) },
        ) {
            CurrencyList(
                selected = form.currency,
                onSelect = { onExecuteIntent(AccountEditIntent.SelectCurrency(it)) },
            )
        }
    }
    if (uiState.closingSheetVisible) {
        AdaptiveSheet(
            title = stringResource(Res.string.edit_statement_title),
            onDismiss = { onExecuteIntent(AccountEditIntent.SetClosingSheetVisible(false)) },
        ) {
            ClosingDayPicker(
                selectedDay = form.statementClosingDay,
                onSelect = { onExecuteIntent(AccountEditIntent.SelectClosingDay(it)) },
                onClear = if (form.settleInstallments) {
                    { onExecuteIntent(AccountEditIntent.ClearStatement) }
                } else {
                    null
                },
            )
        }
    }
    if (uiState.institutionPickerVisible) {
        InstitutionPicker(uiState = uiState, onExecuteIntent = onExecuteIntent)
    }
    if (uiState.deleteConfirmVisible) {
        ConfirmDialog(
            title = stringResource(Res.string.account_delete_title),
            text = stringResource(Res.string.account_delete_text),
            confirmLabel = stringResource(Res.string.account_delete_confirm),
            dismissLabel = stringResource(UiRes.string.cancel),
            destructive = true,
            onConfirm = { onExecuteIntent(AccountEditIntent.ConfirmDelete) },
            onDismiss = { onExecuteIntent(AccountEditIntent.DismissDelete) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditForm(
    uiState: AccountEditUiState,
    onExecuteIntent: (Intent<AccountEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    val colors = VelorTheme.colors
    Column(
        modifier = Modifier.padding(bottom = VelorTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
    ) {
        NameSiglaFields(
            name = form.name,
            sigla = form.sigla,
            nameError = uiState.nameError,
            siglaError = uiState.siglaError,
            namePlaceholder = stringResource(Res.string.edit_name_placeholder),
            onNameChange = { onExecuteIntent(AccountEditIntent.SetName(it)) },
            onSiglaChange = { onExecuteIntent(AccountEditIntent.SetSigla(it)) },
            logoUrl = uiState.logoUrl,
        )
        if (uiState.siglaWarning) {
            Text(
                text = stringResource(Res.string.edit_warning_sigla_taken),
                variant = TextVariant.BodySmall,
                color = colors.muted,
            )
        }
        Field(label = stringResource(Res.string.edit_kind)) { fieldModifier ->
            FlowRow(
                modifier = fieldModifier,
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
            ) {
                AccountKind.entries.forEach { kind ->
                    Chip(
                        text = kind.label(),
                        leadingIcon = kind.icon,
                        selected = form.kind == kind,
                        onClick = { onExecuteIntent(AccountEditIntent.SetKind(kind)) },
                    )
                }
            }
        }
        if (uiState.institutionAvailable) {
            InstitutionGrid(uiState = uiState, onExecuteIntent = onExecuteIntent)
        }
        CurrencyAndBalance(uiState = uiState, onExecuteIntent = onExecuteIntent)
        Column {
            Divider()
            SwitchRow(
                title = stringResource(Res.string.edit_include_total_title),
                subtitle = stringResource(Res.string.edit_include_total_text),
                icon = DesignSystemRes.drawable.ic_house_filled,
                checked = form.includeInTotal,
                onCheckedChange = { onExecuteIntent(AccountEditIntent.SetIncludeInTotal(it)) },
            )
        }
        if (uiState.showSettleInstallments) {
            StatementRow(form = form, onClick = { onExecuteIntent(AccountEditIntent.SetClosingSheetVisible(true)) })
            if (uiState.statementTurnsOn) {
                Text(
                    text = stringResource(Res.string.edit_statement_turns_on),
                    variant = TextVariant.BodySmall,
                    color = colors.muted,
                )
            }
        }
        if (uiState.statementTurnsOff) {
            Text(
                text = stringResource(Res.string.edit_statement_turns_off),
                variant = TextVariant.BodySmall,
                color = colors.muted,
            )
        }
        if (uiState.settleWillTurnOff) {
            Text(
                text = stringResource(Res.string.edit_warning_settle_turns_off),
                variant = TextVariant.BodySmall,
                color = colors.muted,
            )
        }
        if (uiState.saveFailed) {
            FieldError(text = stringResource(Res.string.edit_error_generic))
        }
        if (uiState.canManage) {
            ManageActions(uiState = uiState, onExecuteIntent = onExecuteIntent)
        }
    }
}

@Composable
private fun ManageActions(
    uiState: AccountEditUiState,
    onExecuteIntent: (Intent<AccountEditIntentReceiver>) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        Button(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(
                if (uiState.archived) Res.string.account_unarchive else Res.string.account_archive,
            ),
            variant = ButtonVariant.GhostMuted,
            icon = DesignSystemRes.drawable.ic_archive,
            enabled = !uiState.saving,
            loading = uiState.busy,
            onClick = { onExecuteIntent(AccountEditIntent.ToggleArchive) },
        )
        if (uiState.canDelete) {
            Button(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(Res.string.account_delete),
                variant = ButtonVariant.GhostDestructive,
                icon = DesignSystemRes.drawable.ic_trash,
                enabled = !uiState.busy && !uiState.saving,
                onClick = { onExecuteIntent(AccountEditIntent.RequestDelete) },
            )
        }
    }
}

@Composable
private fun StatementRow(form: AccountForm, onClick: () -> Unit) {
    val day = form.statementClosingDay
    val value = when {
        day != null -> stringResource(Res.string.edit_statement_value_day, day)
        form.settleInstallments -> null
        else -> stringResource(Res.string.edit_statement_value_none)
    }
    ListRow(
        title = stringResource(Res.string.edit_statement_title),
        subtitle = stringResource(
            when {
                day != null -> Res.string.edit_statement_hint_day
                form.settleInstallments -> Res.string.edit_statement_hint_legacy
                else -> Res.string.edit_statement_hint_none
            },
        ),
        icon = DesignSystemRes.drawable.ic_invoice,
        onClick = onClick,
        trailing = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
            ) {
                if (value != null) {
                    Text(
                        text = value,
                        variant = TextVariant.AmountSmall,
                        color = if (day != null) VelorTheme.colors.ink else VelorTheme.colors.muted,
                    )
                }
                Icon(
                    modifier = Modifier.size(VelorTheme.sizing.iconMd),
                    painter = painterResource(DesignSystemRes.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = VelorTheme.colors.muted,
                )
            }
        },
    )
}

@Composable
private fun CurrencyAndBalance(
    uiState: AccountEditUiState,
    onExecuteIntent: (Intent<AccountEditIntentReceiver>) -> Unit,
) {
    val stacked = LocalDensity.current.fontScale >= STACK_FONT_SCALE
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
                CurrencyBlock(modifier = Modifier, uiState = uiState, onExecuteIntent = onExecuteIntent)
                BalanceBlock(modifier = Modifier, uiState = uiState, onExecuteIntent = onExecuteIntent)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
                CurrencyBlock(modifier = Modifier.weight(1f), uiState = uiState, onExecuteIntent = onExecuteIntent)
                BalanceBlock(
                    modifier = Modifier.weight(BALANCE_WEIGHT),
                    uiState = uiState,
                    onExecuteIntent = onExecuteIntent,
                )
            }
        }
        if (uiState.currencyLocked) {
            Box(modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) { CurrencyLockedNote() }
        }
    }
}

@Composable
private fun CurrencyBlock(
    modifier: Modifier,
    uiState: AccountEditUiState,
    onExecuteIntent: (Intent<AccountEditIntentReceiver>) -> Unit,
) {
    val label = stringResource(Res.string.edit_currency)
    Field(modifier = modifier, label = label) { fieldModifier ->
        CurrencyField(
            modifier = fieldModifier,
            label = label,
            currencyCode = uiState.form.currency,
            locked = uiState.currencyLocked,
            onClick = { onExecuteIntent(AccountEditIntent.SetCurrencySheetVisible(true)) },
        )
    }
}

@Composable
private fun BalanceBlock(
    modifier: Modifier,
    uiState: AccountEditUiState,
    onExecuteIntent: (Intent<AccountEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    val label = stringResource(Res.string.edit_opening_balance)
    Field(modifier = modifier, label = label) { fieldModifier ->
        AmountValueField(
            modifier = fieldModifier,
            label = label,
            amount = AmountInput(
                magnitudeCents = form.balanceMagnitudeCents,
                negative = form.balanceNegative,
                prefilled = uiState.balancePrefilled,
            ),
            currencyCode = form.currency,
            showError = false,
            onClick = { onExecuteIntent(AccountEditIntent.SetBalanceSheetVisible(true)) },
        )
    }
}

@Composable
private fun InstitutionGrid(
    uiState: AccountEditUiState,
    onExecuteIntent: (Intent<AccountEditIntentReceiver>) -> Unit,
) {
    val other = stringResource(Res.string.edit_institution_other)
    val search = stringResource(Res.string.edit_institution_search_tile)
    val noInstitution = uiState.form.institutionIspb == null
    val items = uiState.bankGrid.map {
        BankTileItem(name = it.name, sigla = it.suggestedSigla(), logoUrl = it.logoUrl)
    } + listOf(
        BankTileItem(name = other, sigla = "", icon = DesignSystemRes.drawable.ic_account_checking),
        BankTileItem(name = search, sigla = "", icon = DesignSystemRes.drawable.ic_search),
    )
    val otherIndex = uiState.bankGrid.size
    Field(label = stringResource(Res.string.edit_institution)) { fieldModifier ->
        BankTileGrid(
            modifier = fieldModifier,
            items = items,
            selectedIndex = if (noInstitution) otherIndex else uiState.selectedBankIndex,
            onSelect = { index ->
                if (index > otherIndex) {
                    onExecuteIntent(AccountEditIntent.SetInstitutionPickerVisible(true))
                } else {
                    onExecuteIntent(AccountEditIntent.SelectInstitution(uiState.bankGrid.getOrNull(index)?.ispb))
                }
            },
        )
        Text(
            modifier = Modifier.padding(top = VelorTheme.spacing.xs),
            text = stringResource(
                if (noInstitution) {
                    Res.string.edit_institution_hint_none
                } else {
                    Res.string.edit_institution_hint
                },
            ),
            variant = TextVariant.BodySmall,
            color = VelorTheme.colors.muted,
        )
    }
}

@Composable
private fun InstitutionPicker(
    uiState: AccountEditUiState,
    onExecuteIntent: (Intent<AccountEditIntentReceiver>) -> Unit,
) {
    val queryState = rememberSyncedTextFieldState(uiState.institutionQuery) {
        onExecuteIntent(AccountEditIntent.SetInstitutionQuery(it))
    }
    AdaptiveSheet(
        title = stringResource(Res.string.edit_institution_picker_title),
        onDismiss = { onExecuteIntent(AccountEditIntent.SetInstitutionPickerVisible(false)) },
    ) {
        SearchField(
            modifier = Modifier.fillMaxWidth(),
            state = queryState,
            placeholderText = stringResource(Res.string.edit_institution_search),
        )
        Column(modifier = Modifier.heightIn(max = pickerMaxHeight).verticalScroll(rememberScrollState())) {
            ListRow(
                title = stringResource(Res.string.edit_institution_other),
                onClick = { onExecuteIntent(AccountEditIntent.SelectInstitution(null)) },
            )
            uiState.institutionResults.forEach { institution ->
                InstitutionRow(institution = institution) {
                    onExecuteIntent(AccountEditIntent.SelectInstitution(institution.ispb))
                }
            }
            if (uiState.institutionResults.isEmpty() || uiState.institutionResultsTruncated) {
                Text(
                    modifier = Modifier.padding(vertical = VelorTheme.spacing.md),
                    text = stringResource(
                        if (uiState.institutionResults.isEmpty()) {
                            Res.string.edit_institution_no_results
                        } else {
                            Res.string.edit_institution_more
                        },
                    ),
                    variant = TextVariant.BodySmall,
                    color = VelorTheme.colors.muted,
                )
            }
            if (uiState.offersTypedName) {
                ListRow(
                    title = stringResource(Res.string.edit_institution_use_typed, uiState.typedInstitutionName),
                    onClick = { onExecuteIntent(AccountEditIntent.UseTypedName) },
                )
            }
        }
    }
}

@Composable
private fun InstitutionRow(institution: Institution, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = VelorTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        Sigla(text = institution.name, imageUrl = institution.logoUrl)
        ListRow(
            modifier = Modifier.weight(1f),
            title = institution.name,
            subtitle = institution.code?.toString()?.padStart(CODE_DIGITS, '0'),
            onClick = onClick,
        )
    }
}

private const val CODE_DIGITS = 3

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        AccountEditScreen(
            uiState = AccountEditUiState(
                loaded = true,
                form = AccountForm(name = "Nubank", sigla = "NU"),
            ),
        )
    }
}
