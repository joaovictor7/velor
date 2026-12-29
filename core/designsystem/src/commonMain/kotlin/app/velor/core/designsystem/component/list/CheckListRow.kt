package app.velor.core.designsystem.component.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.theme.VelorTheme

@Composable
fun CheckListRow(
    modifier: Modifier = Modifier,
    title: String,
    checked: Boolean,
    titleVariant: TextVariant = TextVariant.BodyMedium,
    titleMaxLines: Int = Int.MAX_VALUE,
    divider: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = VelorTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInteraction()
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
                .defaultMinSize(minHeight = VelorTheme.sizing.controlMd)
                .padding(vertical = VelorTheme.spacing.xxs),
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) Box(modifier = Modifier.clearAndSetSemantics { }) { leading() }
            Text(
                modifier = Modifier.weight(1f),
                text = title,
                variant = titleVariant,
                maxLines = titleMaxLines,
            )
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                colors = CheckboxDefaults.colors(
                    checkedColor = colors.primary,
                    checkmarkColor = colors.onPrimary,
                    uncheckedColor = colors.muted,
                ),
            )
        }
        if (divider) Divider()
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            CheckListRow(title = "Aniversário de 80 anos da vovó em Lisboa", checked = false) { }
            CheckListRow(title = "Viagem França 2026", checked = true) { }
            CheckListRow(
                title = "Nubank",
                checked = true,
                titleVariant = TextVariant.Body,
                titleMaxLines = 1,
                divider = false,
                leading = { Sigla(text = "nu", size = SiglaSize.Small) },
            ) { }
        }
    }
}
