package app.velor.feature.categories.presentation.ui.tagedit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.dialog.ConfirmDialog
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.empty.ErrorState
import app.velor.core.designsystem.component.field.FieldError
import app.velor.core.designsystem.component.field.NameField
import app.velor.core.designsystem.component.form.FormScaffold
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.extension.escapeGoesBack
import app.velor.core.designsystem.extension.rememberExpandedWindowInitialFocus
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.resources.cancel
import app.velor.feature.categories.presentation.ui.tagedit.viewmodel.TagEditIntent
import app.velor.feature.categories.presentation.ui.tagedit.viewmodel.TagEditIntentReceiver
import app.velor.feature.categories.presentation.ui.tagedit.viewmodel.TagEditUiState
import app.velor.feature.categories.resources.Res
import app.velor.core.ui.resources.Res as UiRes
import app.velor.feature.categories.resources.tag_delete
import app.velor.feature.categories.resources.tag_delete_confirm
import app.velor.feature.categories.resources.tag_delete_note
import app.velor.feature.categories.resources.tag_delete_text_many
import app.velor.feature.categories.resources.tag_delete_text_none
import app.velor.feature.categories.resources.tag_delete_text_one
import app.velor.feature.categories.resources.tag_delete_title
import app.velor.feature.categories.resources.tag_edit_duplicate
import app.velor.feature.categories.resources.tag_edit_error_generic
import app.velor.feature.categories.resources.tag_edit_name_placeholder
import app.velor.feature.categories.resources.tag_edit_title_edit
import app.velor.feature.categories.resources.tag_edit_title_new
import app.velor.feature.categories.resources.tag_not_found
import app.velor.feature.categories.resources.tags_error_text
import app.velor.feature.categories.resources.tags_error_title
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun TagEditScreen(
    uiState: TagEditUiState,
    onExecuteIntent: (Intent<TagEditIntentReceiver>) -> Unit = {},
    onClosed: () -> Unit = {},
) {
    FormScaffold(
        title = stringResource(if (uiState.isNew) Res.string.tag_edit_title_new else Res.string.tag_edit_title_edit),
        status = uiState.formStatus,
        dirty = uiState.dirty,
        busy = uiState.busy,
        showSave = uiState.loaded && !uiState.notFound && !uiState.loadFailed,
        saveEnabled = !uiState.busy,
        onSave = { onExecuteIntent(TagEditIntent.Save) },
        onRequestClose = { onExecuteIntent(TagEditIntent.RequestClose) },
        onKeepEditing = { onExecuteIntent(TagEditIntent.KeepEditing) },
        onDiscard = { onExecuteIntent(TagEditIntent.Discard) },
        onClosed = onClosed,
    ) {
        when {
            !uiState.loaded -> Unit
            uiState.loadFailed -> ErrorState(
                title = stringResource(Res.string.tags_error_title),
                text = stringResource(Res.string.tags_error_text),
                onRetry = { onExecuteIntent(TagEditIntent.Retry) },
            )
            uiState.notFound -> EmptyState(title = stringResource(Res.string.tag_not_found))
            else -> EditForm(uiState = uiState, onExecuteIntent = onExecuteIntent)
        }
    }
    uiState.deleteUsage?.let { usage ->
        ConfirmDialog(
            title = stringResource(Res.string.tag_delete_title),
            text = when (usage) {
                0 -> stringResource(Res.string.tag_delete_text_none)
                1 -> stringResource(Res.string.tag_delete_text_one)
                else -> stringResource(Res.string.tag_delete_text_many, usage)
            },
            confirmLabel = stringResource(Res.string.tag_delete_confirm),
            dismissLabel = stringResource(UiRes.string.cancel),
            destructive = true,
            onConfirm = { onExecuteIntent(TagEditIntent.ConfirmDelete) },
            onDismiss = { onExecuteIntent(TagEditIntent.DismissDelete) },
        )
    }
}

@Composable
private fun EditForm(uiState: TagEditUiState, onExecuteIntent: (Intent<TagEditIntentReceiver>) -> Unit) {
    val colors = VelorTheme.colors
    val initialFocus = rememberExpandedWindowInitialFocus(ready = uiState.isNew)
    val expanded = LocalWindowWidthClass.current == WindowWidthClass.Expanded
    Column(
        modifier = Modifier.escapeGoesBack().padding(bottom = VelorTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
    ) {
        NameField(
            modifier = Modifier.focusRequester(initialFocus),
            name = uiState.name,
            nameError = uiState.nameError,
            placeholder = stringResource(Res.string.tag_edit_name_placeholder),
            onNameChange = { onExecuteIntent(TagEditIntent.SetName(it)) },
            onKeyboardAction = if (expanded) {
                KeyboardActionHandler { if (!uiState.busy) onExecuteIntent(TagEditIntent.Save) }
            } else {
                null
            },
            errorText = if (uiState.duplicateName) stringResource(Res.string.tag_edit_duplicate) else null,
        )
        if (uiState.saveFailed) {
            FieldError(text = stringResource(Res.string.tag_edit_error_generic))
        }
        if (!uiState.isNew) {
            Divider()
            Button(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(Res.string.tag_delete),
                variant = ButtonVariant.Destructive,
                enabled = !uiState.busy,
                onClick = { onExecuteIntent(TagEditIntent.RequestDelete) },
            )
            Text(
                text = stringResource(Res.string.tag_delete_note),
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
        TagEditScreen(
            uiState = TagEditUiState(
                loaded = true,
                isNew = false,
                name = "Viagem França 2026",
                initialName = "Viagem França 2026",
            ),
        )
    }
}
