package app.velor.feature.categories.presentation.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.category.CategoryBadge
import app.velor.core.designsystem.component.category.CategoryIconGrid
import app.velor.core.designsystem.component.dialog.ConfirmDialog
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.field.Field
import app.velor.core.designsystem.component.field.FieldError
import app.velor.core.designsystem.component.field.NameField
import app.velor.core.designsystem.component.flow.color
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.flow.icon
import app.velor.core.designsystem.component.form.FormScaffold
import app.velor.core.designsystem.component.segmented.SegmentedControl
import app.velor.core.designsystem.component.segmented.SegmentedOption
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.extension.escapeGoesBack
import app.velor.core.designsystem.extension.rememberExpandedWindowInitialFocus
import app.velor.core.designsystem.resources.category_icon_group
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.resources.cancel
import app.velor.core.ui.resources.try_again
import app.velor.feature.categories.presentation.ui.edit.viewmodel.CategoryEditIntent
import app.velor.feature.categories.presentation.ui.edit.viewmodel.CategoryEditIntentReceiver
import app.velor.feature.categories.presentation.ui.edit.viewmodel.CategoryEditUiState
import app.velor.feature.categories.presentation.ui.edit.viewmodel.CategoryForm
import app.velor.feature.categories.resources.categories_error_text
import app.velor.feature.categories.resources.categories_error_title
import app.velor.feature.categories.resources.category_delete
import app.velor.feature.categories.resources.category_delete_confirm
import app.velor.feature.categories.resources.category_delete_note
import app.velor.feature.categories.resources.category_delete_text_many
import app.velor.feature.categories.resources.category_delete_text_none
import app.velor.feature.categories.resources.category_delete_text_one
import app.velor.feature.categories.resources.category_delete_text_series
import app.velor.feature.categories.resources.category_delete_title
import app.velor.feature.categories.resources.category_edit_error_generic
import app.velor.feature.categories.resources.category_edit_flow
import app.velor.feature.categories.resources.category_edit_flow_expense
import app.velor.feature.categories.resources.category_edit_flow_income
import app.velor.feature.categories.resources.category_edit_flow_locked
import app.velor.feature.categories.resources.category_edit_name_placeholder
import app.velor.feature.categories.resources.category_edit_icon_hint
import app.velor.feature.categories.resources.category_edit_title_edit
import app.velor.feature.categories.resources.category_edit_title_new
import app.velor.feature.categories.resources.category_not_found
import app.velor.feature.categories.resources.category_protected_note
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.ui.resources.Res as UiRes
import app.velor.feature.categories.resources.Res

private val flowOrder = listOf(CategoryFlow.EXPENSE, CategoryFlow.INCOME)

@Composable
internal fun CategoryEditScreen(
    uiState: CategoryEditUiState,
    onExecuteIntent: (Intent<CategoryEditIntentReceiver>) -> Unit = {},
    onBack: () -> Unit = {},
) {
    FormScaffold(
        title = stringResource(
            if (uiState.isNew) Res.string.category_edit_title_new else Res.string.category_edit_title_edit,
        ),
        status = uiState.formStatus,
        dirty = uiState.dirty,
        busy = uiState.busy,
        showSave = uiState.loaded && !uiState.notFound && !uiState.loadFailed,
        saveEnabled = !uiState.busy,
        onSave = { onExecuteIntent(CategoryEditIntent.Save) },
        onRequestClose = { onExecuteIntent(CategoryEditIntent.RequestClose) },
        onKeepEditing = { onExecuteIntent(CategoryEditIntent.KeepEditing) },
        onDiscard = { onExecuteIntent(CategoryEditIntent.Discard) },
        onClosed = onBack,
    ) {
        when {
            !uiState.loaded -> Unit
            uiState.loadFailed -> EmptyState(
                title = stringResource(Res.string.categories_error_title),
                text = stringResource(Res.string.categories_error_text),
                action = {
                    Button(
                        text = stringResource(UiRes.string.try_again),
                        onClick = { onExecuteIntent(CategoryEditIntent.Retry) },
                    )
                },
            )
            uiState.notFound -> EmptyState(title = stringResource(Res.string.category_not_found))
            else -> EditForm(uiState = uiState, onExecuteIntent = onExecuteIntent)
        }
    }
    uiState.deleteUsage?.let { usage ->
        ConfirmDialog(
            title = stringResource(Res.string.category_delete_title),
            text = when {
                usage.series > 0 ->
                    stringResource(Res.string.category_delete_text_series, usage.transactions, usage.series)
                usage.transactions == 0 -> stringResource(Res.string.category_delete_text_none)
                usage.transactions == 1 -> stringResource(Res.string.category_delete_text_one)
                else -> stringResource(Res.string.category_delete_text_many, usage.transactions)
            },
            confirmLabel = stringResource(Res.string.category_delete_confirm),
            dismissLabel = stringResource(UiRes.string.cancel),
            destructive = true,
            onConfirm = { onExecuteIntent(CategoryEditIntent.ConfirmDelete) },
            onDismiss = { onExecuteIntent(CategoryEditIntent.DismissDelete) },
        )
    }
}

private fun CategoryFlow.label() = when (this) {
    CategoryFlow.EXPENSE -> Res.string.category_edit_flow_expense
    CategoryFlow.INCOME -> Res.string.category_edit_flow_income
}

private fun CategoryFlow.flowType() = when (this) {
    CategoryFlow.EXPENSE -> FlowType.Expense
    CategoryFlow.INCOME -> FlowType.Income
}

@Composable
private fun EditForm(
    uiState: CategoryEditUiState,
    onExecuteIntent: (Intent<CategoryEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    val colors = VelorTheme.colors
    val initialFocus = rememberExpandedWindowInitialFocus(ready = uiState.isNew)
    val expanded = LocalWindowWidthClass.current == WindowWidthClass.Expanded
    Column(
        modifier = Modifier.escapeGoesBack().padding(bottom = VelorTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            CategoryBadge(icon = uiState.shownIcon, size = SiglaSize.Large)
        }
        Field(label = stringResource(Res.string.category_edit_flow)) { fieldModifier ->
            SegmentedControl(
                modifier = Modifier.fillMaxWidth().then(fieldModifier),
                options = flowOrder.map { flow ->
                    val type = flow.flowType()
                    SegmentedOption(text = stringResource(flow.label()), icon = type.icon, selectedColor = type.color())
                },
                selectedIndex = flowOrder.indexOf(form.flow),
                enabled = !uiState.flowLocked,
                onSelect = { onExecuteIntent(CategoryEditIntent.SetFlow(flowOrder[it])) },
            )
        }
        if (uiState.flowLocked) {
            Text(
                text = stringResource(Res.string.category_edit_flow_locked),
                variant = TextVariant.BodySmall,
                color = colors.muted,
            )
        }
        NameField(
            modifier = Modifier.focusRequester(initialFocus),
            name = form.name,
            nameError = uiState.nameError,
            placeholder = stringResource(Res.string.category_edit_name_placeholder),
            onNameChange = { onExecuteIntent(CategoryEditIntent.SetName(it)) },
            onKeyboardAction = if (expanded) {
                KeyboardActionHandler { if (!uiState.busy) onExecuteIntent(CategoryEditIntent.Save) }
            } else {
                null
            },
        )
        Field(label = stringResource(DesignSystemRes.string.category_icon_group)) { fieldModifier ->
            CategoryIconGrid(
                modifier = fieldModifier,
                selected = uiState.shownIcon,
                onSelect = { onExecuteIntent(CategoryEditIntent.SetIcon(it)) },
            )
        }
        if (uiState.isNew) {
            Text(
                text = stringResource(Res.string.category_edit_icon_hint),
                variant = TextVariant.BodySmall,
                color = colors.muted,
            )
        }
        if (uiState.saveFailed) {
            FieldError(text = stringResource(Res.string.category_edit_error_generic))
        }
        if (uiState.canDelete) {
            Divider()
            Button(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(Res.string.category_delete),
                variant = ButtonVariant.Destructive,
                enabled = !uiState.busy,
                onClick = { onExecuteIntent(CategoryEditIntent.RequestDelete) },
            )
            Text(
                text = stringResource(Res.string.category_delete_note),
                variant = TextVariant.BodySmall,
                color = colors.muted,
            )
        } else if (uiState.isProtected) {
            Text(
                text = stringResource(Res.string.category_protected_note),
                variant = TextVariant.BodySmall,
                color = colors.muted,
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        CategoryEditScreen(
            uiState = CategoryEditUiState(
                loaded = true,
                isNew = false,
                form = CategoryForm(name = "Alimentação"),
                initialForm = CategoryForm(name = "Alimentação"),
            ),
        )
    }
}
