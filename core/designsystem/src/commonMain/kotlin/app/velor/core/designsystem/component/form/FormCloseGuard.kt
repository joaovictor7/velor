package app.velor.core.designsystem.component.form

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import app.velor.core.designsystem.component.dialog.DiscardChangesDialog
import app.velor.core.designsystem.composition.BackInterceptor
import app.velor.core.ui.util.FormStatus

/**
 * Closing behavior of a form, for screens whose layout is not a [FormScaffold]: back is intercepted while [dirty],
 * saving or [busy] (another write in flight; the owner ignores the close request then), the discard dialog follows
 * [FormStatus.discardConfirmVisible] and [onClosed] runs once [FormStatus.closed] turns true.
 */
@Composable
fun FormCloseGuard(
    status: FormStatus,
    dirty: Boolean,
    busy: Boolean = false,
    onRequestClose: () -> Unit,
    onKeepEditing: () -> Unit,
    onDiscard: () -> Unit,
    onClosed: () -> Unit,
) {
    LaunchedEffect(status.closed) { if (status.closed) onClosed() }
    BackInterceptor(enabled = dirty || status.saving || busy, onBack = onRequestClose)
    if (status.discardConfirmVisible) {
        DiscardChangesDialog(onKeepEditing = onKeepEditing, onDiscard = onDiscard)
    }
}
