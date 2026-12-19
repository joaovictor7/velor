package app.velor.core.designsystem.component.form

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.scaffold.rememberHeaderInScroll
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.form_save
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.ui.util.FormStatus
import org.jetbrains.compose.resources.stringResource

private val contentMaxWidth = VelorTheme.sizing.maxWidthContent

/**
 * Screen of a form: header with back and save, scrolling body, back interception while [dirty], saving or [busy] and
 * the discard dialog. [onClosed] runs once [FormStatus.closed] turns true.
 */
@Composable
fun FormScaffold(
    title: String,
    status: FormStatus,
    dirty: Boolean,
    busy: Boolean = false,
    showSave: Boolean,
    saveEnabled: Boolean = true,
    onSave: () -> Unit,
    onRequestClose: () -> Unit,
    onKeepEditing: () -> Unit,
    onDiscard: () -> Unit,
    onClosed: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    FormCloseGuard(
        status = status,
        dirty = dirty,
        busy = busy,
        onRequestClose = onRequestClose,
        onKeepEditing = onKeepEditing,
        onDiscard = onDiscard,
        onClosed = onClosed,
    )
    val header: @Composable () -> Unit = {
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
    val headerInScroll = rememberHeaderInScroll()
    val topBar: (@Composable () -> Unit)? = if (headerInScroll) {
        null
    } else {
        { ContentContainer(maxWidth = contentMaxWidth, header = header) }
    }
    AppScaffold(topBar = topBar) {
        ContentContainer(
            modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()),
            maxWidth = contentMaxWidth,
            header = if (headerInScroll) header else null,
            content = content,
        )
    }
}
