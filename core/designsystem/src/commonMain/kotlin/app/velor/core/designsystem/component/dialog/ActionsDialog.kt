package app.velor.core.designsystem.component.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme

/**
 * A dialog with up to three stacked actions: an optional [primaryLabel], a destructive [dangerLabel] and a
 * [dismissLabel]. While [busy] the primary action shows progress and the other two are disabled, and the dialog cannot
 * be dismissed. [error] is shown under [text] in the expense color.
 */
@Composable
fun ActionsDialog(
    title: String,
    text: String,
    dangerLabel: String,
    dismissLabel: String,
    onDanger: () -> Unit,
    onDismiss: () -> Unit,
    primaryLabel: String? = null,
    onPrimary: () -> Unit = {},
    error: String? = null,
    busy: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(text = title, variant = TextVariant.Title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                Text(text = text, variant = TextVariant.BodySmall)
                if (error != null) {
                    Text(text = error, variant = TextVariant.BodySmall, color = VelorTheme.colors.expense)
                }
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
            ) {
                if (primaryLabel != null) {
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        text = primaryLabel,
                        loading = busy,
                        onClick = onPrimary,
                    )
                }
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    text = dangerLabel,
                    variant = ButtonVariant.Destructive,
                    enabled = !busy,
                    onClick = onDanger,
                )
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    text = dismissLabel,
                    variant = ButtonVariant.Ghost,
                    enabled = !busy,
                    onClick = onDismiss,
                )
            }
        },
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ActionsDialog(
            title = "Sair sem enviar as alterações?",
            text = "3 alterações feitas neste aparelho ainda não foram para a sua conta.",
            primaryLabel = "Sincronizar e sair",
            dangerLabel = "Sair mesmo assim",
            dismissLabel = "Cancelar",
            error = "O servidor não respondeu. Tente de novo em alguns minutos.",
            onPrimary = { },
            onDanger = { },
            onDismiss = { },
        )
    }
}
