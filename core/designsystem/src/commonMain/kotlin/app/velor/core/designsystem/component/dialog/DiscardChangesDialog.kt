package app.velor.core.designsystem.component.dialog

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.discard_changes_confirm
import app.velor.core.designsystem.resources.discard_changes_keep
import app.velor.core.designsystem.resources.discard_changes_text
import app.velor.core.designsystem.resources.discard_changes_title
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

/** Asks whether to throw away what was typed; pair it with a back interceptor while the form is dirty. */
@Composable
fun DiscardChangesDialog(onKeepEditing: () -> Unit, onDiscard: () -> Unit) {
    ConfirmDialog(
        title = stringResource(Res.string.discard_changes_title),
        text = stringResource(Res.string.discard_changes_text),
        confirmLabel = stringResource(Res.string.discard_changes_confirm),
        dismissLabel = stringResource(Res.string.discard_changes_keep),
        destructive = true,
        onConfirm = onDiscard,
        onDismiss = onKeepEditing,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        DiscardChangesDialog(onKeepEditing = { }, onDiscard = { })
    }
}
