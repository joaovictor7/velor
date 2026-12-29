package app.velor.core.designsystem.component.info

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.chip.ActionChip
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.icontile.IconTile
import app.velor.core.designsystem.component.progress.InstallmentMarks
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_calendar
import app.velor.core.designsystem.resources.ic_hash
import app.velor.core.designsystem.resources.ic_recurrence
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource

@Composable
fun InfoRow(
    modifier: Modifier = Modifier,
    label: String,
    showLabel: Boolean = true,
    value: String,
    icon: DrawableResource? = null,
    leading: (@Composable () -> Unit)? = null,
    extra: (@Composable () -> Unit)? = null,
) {
    InfoRowFrame(
        modifier = modifier,
        mark = {
            when {
                leading != null -> leading()
                icon != null -> IconTile(icon = icon)
            }
        },
    ) {
        if (showLabel) Text(text = label, variant = TextVariant.Caption, color = VelorTheme.colors.muted)
        val spoken = if (showLabel) Modifier else Modifier.semantics { contentDescription = "$label, $value" }
        Text(
            modifier = spoken,
            text = value,
            variant = TextVariant.BodyMedium,
        )
        extra?.invoke()
    }
}

@Composable
fun InfoRow(
    modifier: Modifier = Modifier,
    label: String,
    icon: DrawableResource,
    content: @Composable () -> Unit,
) {
    InfoRowFrame(
        modifier = modifier,
        mark = { IconTile(modifier = Modifier.semantics { contentDescription = label }, icon = icon) },
    ) { content() }
}

@Composable
private fun InfoRowFrame(
    modifier: Modifier,
    mark: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = VelorTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            mark()
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
                content = content,
            )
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
            InfoRow(label = "Tags", icon = Res.drawable.ic_hash) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                ) {
                    ActionChip(text = "Aniversário de 80 anos da vovó em Lisboa") { }
                    ActionChip(text = "Trabalho") { }
                    ActionChip(text = "Viagem França 2026") { }
                }
            }
        }
    }
}
