package app.velor.core.designsystem.component.field

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.theme.VelorTheme

/**
 * Secondary option of a form, to stand near its main button: a square check box, [text] and a quiet [hint] below it.
 * It has no border, so it does not compete with the button. The whole row is clickable.
 */
@Composable
fun CheckRow(
    modifier: Modifier = Modifier,
    text: String,
    hint: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.medium)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else VelorTheme.opacity.disabled)
            .heightIn(min = VelorTheme.sizing.controlMd)
            .clip(shape)
            .pointerInteraction(shape = shape, enabled = enabled)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(VelorTheme.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        verticalAlignment = Alignment.Top,
    ) {
        // Always drawn as enabled: the row already fades both the box and the text.
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(
                checkedColor = colors.primary,
                checkmarkColor = colors.onPrimary,
                uncheckedColor = colors.muted,
            ),
        )
        Column(
            modifier = Modifier.weight(1f).padding(top = VelorTheme.spacing.xxxs),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxxs),
        ) {
            Text(text = text, variant = TextVariant.BodyMedium)
            Text(text = hint, variant = TextVariant.Caption, color = colors.muted)
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            listOf(true, false).forEach { enabled ->
                listOf(false, true).forEach { checked ->
                    CheckRow(
                        text = "Manter conectado",
                        hint = "Não marque em computador compartilhado.",
                        checked = checked,
                        enabled = enabled,
                    ) { }
                }
            }
        }
    }
}
