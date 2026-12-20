package app.velor.core.designsystem.component.statement

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.icontile.IconTile
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_chevron_left
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.resources.ic_invoice
import app.velor.core.designsystem.resources.statement_invoice_next
import app.velor.core.designsystem.resources.statement_invoice_previous
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Row of the detail that says which card invoice an installment falls on, with an arrow on each side to move it to
 * the previous or the next invoice. A null [onPrevious] or [onNext] leaves that arrow faded and disabled, also for
 * screen readers. [previousDescription] and [nextDescription] are only spoken.
 */
@Composable
fun InstallmentInvoiceRow(
    modifier: Modifier = Modifier,
    title: String,
    supportingText: String,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    previousDescription: String = stringResource(Res.string.statement_invoice_previous),
    nextDescription: String = stringResource(Res.string.statement_invoice_next),
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = VelorTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            IconTile(icon = Res.drawable.ic_invoice)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
                Text(text = title, variant = TextVariant.BodyMedium)
                Text(text = supportingText, variant = TextVariant.Caption, color = VelorTheme.colors.muted)
            }
            IconButton(enabled = onPrevious != null, onClick = { onPrevious?.invoke() }) {
                Icon(
                    modifier = Modifier.size(VelorTheme.sizing.iconMd),
                    painter = painterResource(Res.drawable.ic_chevron_left),
                    contentDescription = previousDescription,
                )
            }
            IconButton(enabled = onNext != null, onClick = { onNext?.invoke() }) {
                Icon(
                    modifier = Modifier.size(VelorTheme.sizing.iconMd),
                    painter = painterResource(Res.drawable.ic_chevron_right),
                    contentDescription = nextDescription,
                )
            }
        }
        Divider()
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            InstallmentInvoiceRow(
                title = "Fatura de dezembro",
                supportingText = "As próximas vão junto.",
                onPrevious = {},
                onNext = {},
            )
            InstallmentInvoiceRow(
                title = "Fatura de dezembro",
                supportingText = "As próximas vão junto.",
                onPrevious = null,
                onNext = {},
            )
        }
    }
}
