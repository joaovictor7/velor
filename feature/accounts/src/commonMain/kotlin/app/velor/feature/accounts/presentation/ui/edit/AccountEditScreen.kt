package app.velor.feature.accounts.presentation.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.common.extension.fromDateToString
import app.velor.core.designsystem.component.amount.AmountEntry
import app.velor.core.designsystem.component.account.icon
import app.velor.core.designsystem.component.bank.BankTileGrid
import app.velor.core.designsystem.component.bank.BankTileItem
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.choice.ChoiceCard
import app.velor.core.designsystem.component.installment.InstallmentCalendar
import app.velor.core.designsystem.component.installment.InstallmentCalendarDay
import app.velor.core.designsystem.component.installment.enums.CalendarMark
import app.velor.core.designsystem.resources.ic_calendar
import app.velor.core.designsystem.resources.ic_house_filled
import app.velor.core.designsystem.resources.ic_money
import app.velor.core.domain.finance.rule.suggestedSigla
import app.velor.core.designsystem.component.field.NameSiglaFields
import app.velor.core.designsystem.component.form.FormScaffold
import app.velor.core.designsystem.component.chip.Chip
import app.velor.core.designsystem.component.dialog.DateDialog
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.list.ListRow
import app.velor.core.designsystem.component.list.SwitchRow
import app.velor.core.designsystem.component.money.MoneyText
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
import app.velor.core.domain.finance.model.signedAmount
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Institution
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.accounts.presentation.ui.component.label
import app.velor.feature.accounts.presentation.ui.edit.viewmodel.AccountEditIntent
import app.velor.feature.accounts.presentation.ui.edit.viewmodel.AccountEditIntentReceiver
import app.velor.feature.accounts.presentation.ui.edit.viewmodel.AccountEditUiState
import app.velor.feature.accounts.presentation.ui.edit.viewmodel.AccountForm
import app.velor.feature.accounts.resources.Res
import app.velor.feature.accounts.resources.account_not_found
import app.velor.feature.accounts.resources.edit_error_generic
import app.velor.feature.accounts.resources.edit_include_total_text
import app.velor.feature.accounts.resources.edit_include_total_title
import app.velor.feature.accounts.resources.edit_institution
import app.velor.feature.accounts.resources.edit_institution_more
import app.velor.feature.accounts.resources.edit_institution_no_results
import app.velor.feature.accounts.resources.edit_institution_none
import app.velor.feature.accounts.resources.edit_institution_other
import app.velor.feature.accounts.resources.edit_institution_picker_title
import app.velor.feature.accounts.resources.edit_institution_search
import app.velor.feature.accounts.resources.edit_kind
import app.velor.feature.accounts.resources.edit_name_placeholder
import app.velor.feature.accounts.resources.edit_opening_balance
import app.velor.feature.accounts.resources.edit_opening_date
import app.velor.feature.accounts.resources.edit_settle_all_calendar
import app.velor.feature.accounts.resources.edit_settle_all_text
import app.velor.feature.accounts.resources.edit_settle_all_title
import app.velor.feature.accounts.resources.edit_settle_each_calendar
import app.velor.feature.accounts.resources.edit_settle_each_text
import app.velor.feature.accounts.resources.edit_settle_each_title
import app.velor.feature.accounts.resources.edit_settle_text
import app.velor.feature.accounts.resources.edit_settle_title
import app.velor.feature.accounts.resources.edit_title_edit
import app.velor.feature.accounts.resources.edit_title_new
import app.velor.feature.accounts.resources.edit_warning_settle_turns_off
import app.velor.feature.accounts.resources.edit_warning_sigla_taken
import app.velor.feature.accounts.resources.accounts_error_text
import app.velor.feature.accounts.resources.accounts_error_title
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.ui.resources.Res as UiRes
import app.velor.core.ui.resources.ok
import app.velor.core.ui.resources.try_again

private val pickerMaxHeight = VelorTheme.sizing.maxHeightList
private const val OTHER_BANK_MARK = "+"
private const val CALENDAR_BLANKS = 2
private val dueDays = listOf(5, 12, 19)
private val settleAllMarks = listOf(InstallmentCalendarDay(1, CalendarMark.Invoice)) +
    dueDays.map { InstallmentCalendarDay(it, CalendarMark.Paid) }
private val settleEachMarks = dueDays.map { InstallmentCalendarDay(it, CalendarMark.Pending) }

@Composable
internal fun AccountEditScreen(
    uiState: AccountEditUiState,
    onExecuteIntent: (Intent<AccountEditIntentReceiver>) -> Unit = {},
    onBack: () -> Unit = {},
) {
    FormScaffold(
        title = stringResource(if (uiState.isNew) Res.string.edit_title_new else Res.string.edit_title_edit),
        status = uiState.formStatus,
        dirty = uiState.dirty,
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
                onKey = { onExecuteIntent(AccountEditIntent.PressBalanceKey(it)) },
            )
        }
    }
    val date = form.openingDate
    if (uiState.datePickerVisible && date != null) {
        DateDialog(
            date = date,
            maxDate = uiState.maxDate,
            onConfirm = { onExecuteIntent(AccountEditIntent.SetOpeningDate(it)) },
            onDismiss = { onExecuteIntent(AccountEditIntent.SetDatePickerVisible(false)) },
        )
    }
    if (uiState.institutionPickerVisible) {
        InstitutionPicker(uiState = uiState, onExecuteIntent = onExecuteIntent)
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
        )
        if (uiState.siglaTaken && !uiState.siglaError) {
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
                        text = stringResource(kind.label),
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
        Column {
            Divider()
            ListRow(
                title = stringResource(Res.string.edit_opening_balance),
                icon = DesignSystemRes.drawable.ic_money,
                onClick = { onExecuteIntent(AccountEditIntent.SetBalanceSheetVisible(true)) },
                trailing = {
                    MoneyText(
                        cents = signedAmount(form.balanceMagnitudeCents, form.balanceNegative),
                        variant = TextVariant.AmountSmall,
                    )
                },
            )
            ListRow(
                title = stringResource(Res.string.edit_opening_date),
                icon = DesignSystemRes.drawable.ic_calendar,
                onClick = { onExecuteIntent(AccountEditIntent.SetDatePickerVisible(true)) },
                trailing = {
                    Text(
                        text = form.openingDate?.fromDateToString("dd/MM/yyyy").orEmpty(),
                        variant = TextVariant.MonoCaption,
                    )
                },
            )
            SwitchRow(
                title = stringResource(Res.string.edit_include_total_title),
                subtitle = stringResource(Res.string.edit_include_total_text),
                icon = DesignSystemRes.drawable.ic_house_filled,
                checked = form.includeInTotal,
                onCheckedChange = { onExecuteIntent(AccountEditIntent.SetIncludeInTotal(it)) },
            )
        }
        if (uiState.showSettleInstallments) {
            SettleChoice(
                settle = form.settleInstallments,
                onSelect = { onExecuteIntent(AccountEditIntent.SetSettleInstallments(it)) },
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
    }
}

@Composable
private fun InstitutionGrid(
    uiState: AccountEditUiState,
    onExecuteIntent: (Intent<AccountEditIntentReceiver>) -> Unit,
) {
    val other = stringResource(Res.string.edit_institution_other)
    val items = uiState.bankGrid.map {
        BankTileItem(name = it.name, sigla = it.suggestedSigla(), logoUrl = it.logoUrl)
    } + BankTileItem(name = other, sigla = OTHER_BANK_MARK)
    Field(label = stringResource(Res.string.edit_institution)) { fieldModifier ->
        BankTileGrid(
            modifier = fieldModifier,
            items = items,
            selectedIndex = uiState.selectedBankIndex,
            onSelect = { index ->
                val bank = uiState.bankGrid.getOrNull(index)
                if (bank == null) {
                    onExecuteIntent(AccountEditIntent.SetInstitutionPickerVisible(true))
                } else {
                    val ispb = bank.ispb.takeIf { it != uiState.form.institutionIspb }
                    onExecuteIntent(AccountEditIntent.SelectInstitution(ispb))
                }
            },
        )
    }
}

@Composable
private fun SettleChoice(settle: Boolean, onSelect: (Boolean) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        Field(label = stringResource(Res.string.edit_settle_title)) { fieldModifier ->
            Column(
                modifier = fieldModifier.selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
            ) {
                ChoiceCard(
                    title = stringResource(Res.string.edit_settle_all_title),
                    text = stringResource(Res.string.edit_settle_all_text),
                    selected = settle,
                    onClick = { onSelect(true) },
                ) {
                    InstallmentCalendar(
                        marks = settleAllMarks,
                        description = stringResource(Res.string.edit_settle_all_calendar),
                        leadingBlanks = CALENDAR_BLANKS,
                    )
                }
                ChoiceCard(
                    title = stringResource(Res.string.edit_settle_each_title),
                    text = stringResource(Res.string.edit_settle_each_text),
                    selected = !settle,
                    onClick = { onSelect(false) },
                ) {
                    InstallmentCalendar(
                        marks = settleEachMarks,
                        description = stringResource(Res.string.edit_settle_each_calendar),
                        leadingBlanks = CALENDAR_BLANKS,
                    )
                }
            }
        }
        Text(
            text = stringResource(Res.string.edit_settle_text),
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
                title = stringResource(Res.string.edit_institution_none),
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
                form = AccountForm(name = "Nubank", sigla = "NU", openingDate = LocalDate(2026, 12, 1)),
            ),
        )
    }
}
