package app.velor.core.designsystem.component.info

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.icontile.IconTile
import app.velor.core.designsystem.component.progress.InstallmentMarks
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_calendar
import app.velor.core.designsystem.resources.ic_recurrence
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource

/**
 * Label and value of the detail, with a leading mark: [leading] (an account logo, for instance) or else an [icon]
 * tile. [extra] goes under the value, such as the installment marks. With [showLabel] false the mark says what the
 * value is, and the label is only spoken.
 */
@Composable
fun InfoRow(
    modifier: Modifier = Modifier,
    label: String,
    showLabel: Boolean = true,
    value: String,
    valueColor: Color = Color.Unspecified,
    icon: DrawableResource? = null,
    leading: (@Composable () -> Unit)? = null,
    extra: (@Composable () -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = VelorTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            when {
                leading != null -> leading()
                icon != null -> IconTile(icon = icon)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
                if (showLabel) Text(text = label, variant = TextVariant.Caption, color = VelorTheme.colors.muted)
                val spoken = if (showLabel) Modifier else Modifier.semantics { contentDescription = "$label, $value" }
                Text(
                    modifier = spoken,
                    text = value,
                    variant = TextVariant.BodyMedium,
                    color = valueColor,
                )
                extra?.invoke()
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
            InfoRow(label = "Data", value = "18 de dezembro", icon = Res.drawable.ic_calendar)
            InfoRow(label = "Data", showLabel = false, value = "Sex, 18/12/2026", icon = Res.drawable.ic_calendar)
            InfoRow(
                label = "Repetição",
                value = "Parcela 4 de 10",
                icon = Res.drawable.ic_recurrence,
                extra = { InstallmentMarks(current = 4, total = 10) },
            )
            InfoRow(
                label = "Conta",
                value = "Nubank",
                leading = { Sigla(text = "nu", size = SiglaSize.Regular) },
            )
        }
    }
}
