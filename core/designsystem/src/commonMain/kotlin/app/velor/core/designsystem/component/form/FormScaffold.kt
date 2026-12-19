package app.velor.core.designsystem.component.form

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.dialog.DiscardChangesDialog
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.composition.BackInterceptor
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.form_save
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.ui.util.FormStatus
import org.jetbrains.compose.resources.stringResource

private val contentMaxWidth = VelorTheme.sizing.maxWidthContent

/**
 * Screen of a form: header with back and save, scrolling body, back interception while [dirty] or saving and the
 * discard dialog. [onClosed] runs once [FormStatus.closed] turns true.
 */
@Composable
fun FormScaffold(
    title: String,
    status: FormStatus,
    dirty: Boolean,
    showSave: Boolean,
    saveEnabled: Boolean = true,
    onSave: () -> Unit,
    onRequestClose: () -> Unit,
    onKeepEditing: () -> Unit,
    onDiscard: () -> Unit,
    onClosed: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    LaunchedEffect(status.closed) { if (status.closed) onClosed() }
    BackInterceptor(enabled = dirty || status.saving, onBack = onRequestClose)
    AppScaffold(
        topBar = {
            ContentContainer(maxWidth = contentMaxWidth) {
                ScreenHeader(
                    title = title,
                    compact = true,
                    onBack = onRequestClose,
                    actions = if (showSave) {
                        {
                            Button(
                                text = stringResource(Res.string.form_save),
                                variant = ButtonVariant.Ghost,
                                enabled = saveEnabled,
                                loading = status.saving,
                                onClick = onSave,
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
            content = content,
        )
    }
    if (status.discardConfirmVisible) {
        DiscardChangesDialog(onKeepEditing = onKeepEditing, onDiscard = onDiscard)
    }
}
