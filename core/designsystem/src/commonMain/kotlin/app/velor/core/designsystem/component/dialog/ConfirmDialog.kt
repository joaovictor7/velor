package app.velor.core.designsystem.component.dialog

import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    dismissLabel: String,
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, variant = TextVariant.Title) },
        text = { Text(text = text, variant = TextVariant.BodySmall) },
        dismissButton = {
            Button(text = dismissLabel, variant = ButtonVariant.Ghost, onClick = onDismiss)
        },
        confirmButton = {
            Button(
                text = confirmLabel,
                variant = if (destructive) ButtonVariant.Destructive else ButtonVariant.Primary,
                onClick = onConfirm,
            )
        },
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ConfirmDialog(
            title = "Sair da conta?",
            text = "Seus dados continuam guardados neste aparelho.",
            confirmLabel = "Sair",
            dismissLabel = "Cancelar",
            destructive = true,
            onConfirm = { },
            onDismiss = { },
        )
    }
}
