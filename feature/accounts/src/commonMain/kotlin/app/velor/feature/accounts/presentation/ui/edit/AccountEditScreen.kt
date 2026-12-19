package app.velor.feature.accounts.presentation.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.common.extension.fromDateToString
import app.velor.core.designsystem.component.amount.AmountEntry
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.chip.Chip
import app.velor.core.designsystem.component.dialog.ConfirmDialog
import app.velor.core.designsystem.component.dialog.DateDialog
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.list.ListRow
import app.velor.core.designsystem.component.list.SwitchRow
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.textfield.SearchField
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.designsystem.component.textfield.rememberSyncedTextFieldState
import app.velor.core.designsystem.composition.BackInterceptor
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.signedAmount
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Institution
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.accounts.presentation.ui.component.label
import app.velor.feature.accounts.presentation.ui.edit.viewmodel.AccountEditIntent
import app.velor.feature.accounts.presentation.ui.edit.viewmodel.AccountEditIntentReceiver
import app.velor.feature.accounts.presentation.ui.edit.viewmodel.AccountEditUiEvent
import app.velor.feature.accounts.presentation.ui.edit.viewmodel.AccountEditUiState
import app.velor.feature.accounts.presentation.ui.edit.viewmodel.AccountForm
import app.velor.feature.accounts.resources.Res
import app.velor.feature.accounts.resources.account_not_found
import app.velor.feature.accounts.resources.edit_discard_confirm
import app.velor.feature.accounts.resources.edit_discard_keep
import app.velor.feature.accounts.resources.edit_discard_text
import app.velor.feature.accounts.resources.edit_discard_title
import app.velor.feature.accounts.resources.edit_error_generic
import app.velor.feature.accounts.resources.edit_error_name
import app.velor.feature.accounts.resources.edit_error_sigla
import app.velor.feature.accounts.resources.edit_include_total_text
import app.velor.feature.accounts.resources.edit_include_total_title
import app.velor.feature.accounts.resources.edit_institution
import app.velor.feature.accounts.resources.edit_institution_no_results
import app.velor.feature.accounts.resources.edit_institution_none
import app.velor.feature.accounts.resources.edit_institution_picker_title
import app.velor.feature.accounts.resources.edit_institution_search
import app.velor.feature.accounts.resources.edit_kind
import app.velor.feature.accounts.resources.edit_name
import app.velor.feature.accounts.resources.edit_name_placeholder
import app.velor.feature.accounts.resources.edit_opening_balance
import app.velor.feature.accounts.resources.edit_opening_date
import app.velor.feature.accounts.resources.edit_save
import app.velor.feature.accounts.resources.edit_settle_text
import app.velor.feature.accounts.resources.edit_settle_title
import app.velor.feature.accounts.resources.edit_sigla
import app.velor.feature.accounts.resources.edit_title_edit
import app.velor.feature.accounts.resources.edit_title_new
import app.velor.feature.accounts.resources.edit_warning_sigla_taken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import app.velor.core.ui.resources.Res as UiRes
import app.velor.core.ui.resources.ok

private val contentMaxWidth = VelorTheme.sizing.maxWidthContent
private val siglaFieldWidth = VelorTheme.sizing.controlLg + VelorTheme.spacing.lg
private val pickerMaxHeight = VelorTheme.sizing.maxWidthWide

@Composable
internal fun AccountEditScreen(
    uiState: AccountEditUiState,
    uiEvent: Flow<AccountEditUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<AccountEditIntentReceiver>) -> Unit = {},
    onBack: () -> Unit = {},
) {
    UiEventsObserver(uiEvent) {
        when (it) {
            AccountEditUiEvent.Close -> onBack()
        }
    }
    BackInterceptor(enabled = uiState.dirty && !uiState.saving) { onExecuteIntent(AccountEditIntent.RequestClose) }
    AppScaffold(
        topBar = {
            ContentContainer(maxWidth = contentMaxWidth) {
                ScreenHeader(
                    title = stringResource(
                        if (uiState.isNew) Res.string.edit_title_new else Res.string.edit_title_edit,
                    ),
                    compact = true,
                    onBack = { onExecuteIntent(AccountEditIntent.RequestClose) },
                    actions = if (uiState.loaded && !uiState.notFound) {
                        {
                            Button(
                                text = stringResource(Res.string.edit_save),
                                variant = ButtonVariant.Ghost,
                                loading = uiState.saving,
                                onClick = { onExecuteIntent(AccountEditIntent.Save) },
                            )
                        }
                    } else {
                        null
                    },
                )
            }
        },
    ) {
        ContentContainer(
            modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()),
            maxWidth = contentMaxWidth,
        ) {
            when {
                !uiState.loaded -> Unit
                uiState.notFound -> EmptyState(title = stringResource(Res.string.account_not_found))
                else -> EditForm(uiState = uiState, onExecuteIntent = onExecuteIntent)
            }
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
                magnitudeCents = form.balanceMagnitudeCents,
                negative = form.balanceNegative,
                onChange = { magnitude, negative ->
                    onExecuteIntent(AccountEditIntent.SetBalance(magnitude, negative))
                },
            )
        }
    }
    val date = form.openingDate
    if (uiState.datePickerVisible && date != null) {
        DateDialog(
            date = date,
            onConfirm = { onExecuteIntent(AccountEditIntent.SetOpeningDate(it)) },
            onDismiss = { onExecuteIntent(AccountEditIntent.SetDatePickerVisible(false)) },
        )
    }
    if (uiState.institutionPickerVisible) {
        InstitutionPicker(uiState = uiState, onExecuteIntent = onExecuteIntent)
    }
    if (uiState.discardConfirmVisible) {
        ConfirmDialog(
            title = stringResource(Res.string.edit_discard_title),
            text = stringResource(Res.string.edit_discard_text),
            confirmLabel = stringResource(Res.string.edit_discard_confirm),
            dismissLabel = stringResource(Res.string.edit_discard_keep),
            destructive = true,
            onConfirm = { onExecuteIntent(AccountEditIntent.Discard) },
            onDismiss = { onExecuteIntent(AccountEditIntent.KeepEditing) },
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
    val nameState = rememberSyncedTextFieldState(form.name) { onExecuteIntent(AccountEditIntent.SetName(it)) }
    val siglaState = rememberSyncedTextFieldState(form.sigla) { onExecuteIntent(AccountEditIntent.SetSigla(it)) }
    Column(
        modifier = Modifier.padding(vertical = VelorTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
            Field(modifier = Modifier.weight(1f), label = stringResource(Res.string.edit_name)) {
                TextField(
                    modifier = Modifier.fillMaxWidth(),
                    state = nameState,
                    placeholderText = stringResource(Res.string.edit_name_placeholder),
                    isError = uiState.nameError,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next,
                    ),
                )
            }
            Field(modifier = Modifier.width(siglaFieldWidth), label = stringResource(Res.string.edit_sigla)) {
                TextField(
                    modifier = Modifier.fillMaxWidth(),
                    state = siglaState,
                    isError = uiState.siglaError,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Done,
                    ),
                )
            }
        }
        if (uiState.nameError) {
            FieldError(stringResource(Res.string.edit_error_name))
        }
        if (uiState.siglaError) {
            FieldError(stringResource(Res.string.edit_error_sigla))
        }
        if (uiState.siglaTaken && !uiState.siglaError) {
            Text(
                text = stringResource(Res.string.edit_warning_sigla_taken),
                variant = TextVariant.BodySmall,
                color = colors.muted,
            )
        }
        Field(label = stringResource(Res.string.edit_kind)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
            ) {
                AccountKind.entries.forEach { kind ->
                    Chip(
                        text = stringResource(kind.label),
                        selected = form.kind == kind,
                        onClick = { onExecuteIntent(AccountEditIntent.SetKind(kind)) },
                    )
                }
            }
        }
        Column {
            Divider()
            if (uiState.institutionAvailable) {
                ListRow(
                    title = stringResource(Res.string.edit_institution),
                    onClick = { onExecuteIntent(AccountEditIntent.SetInstitutionPickerVisible(true)) },
                    trailing = {
                        Text(
                            text = uiState.institutionName ?: stringResource(Res.string.edit_institution_none),
                            variant = TextVariant.BodySmall,
                            color = colors.muted,
                            maxLines = 1,
                        )
                    },
                )
                Divider()
            }
            ListRow(
                title = stringResource(Res.string.edit_opening_balance),
                onClick = { onExecuteIntent(AccountEditIntent.SetBalanceSheetVisible(true)) },
                trailing = {
                    MoneyText(
                        cents = signedAmount(form.balanceMagnitudeCents, form.balanceNegative),
                        variant = TextVariant.AmountSmall,
                    )
                },
            )
            Divider()
            ListRow(
                title = stringResource(Res.string.edit_opening_date),
                onClick = { onExecuteIntent(AccountEditIntent.SetDatePickerVisible(true)) },
                trailing = {
                    Text(
                        text = form.openingDate?.fromDateToString("dd/MM/yyyy").orEmpty(),
                        variant = TextVariant.MonoCaption,
                    )
                },
            )
            Divider()
            SwitchRow(
                title = stringResource(Res.string.edit_include_total_title),
                subtitle = stringResource(Res.string.edit_include_total_text),
                checked = form.includeInTotal,
                onCheckedChange = { onExecuteIntent(AccountEditIntent.SetIncludeInTotal(it)) },
            )
            if (uiState.showSettleInstallments) {
                SwitchRow(
                    title = stringResource(Res.string.edit_settle_title),
                    subtitle = stringResource(Res.string.edit_settle_text),
                    checked = form.settleInstallments,
                    onCheckedChange = { onExecuteIntent(AccountEditIntent.SetSettleInstallments(it)) },
                )
            }
        }
        if (uiState.saveFailed) {
            FieldError(stringResource(Res.string.edit_error_generic))
        }
    }
}

@Composable
private fun FieldError(text: String) {
    Text(text = text, variant = TextVariant.BodySmall, color = VelorTheme.colors.expense)
}

@Composable
private fun Field(modifier: Modifier = Modifier, label: String, content: @Composable () -> Unit) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        Text(text = label, variant = TextVariant.Kicker)
        content()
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
            Divider()
            uiState.institutionResults.forEach { institution ->
                InstitutionRow(institution = institution) {
                    onExecuteIntent(AccountEditIntent.SelectInstitution(institution.ispb))
                }
                Divider()
            }
            if (uiState.institutionResults.isEmpty()) {
                Text(
                    modifier = Modifier.padding(vertical = VelorTheme.spacing.md),
                    text = stringResource(Res.string.edit_institution_no_results),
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
