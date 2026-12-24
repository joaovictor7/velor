package app.velor.core.designsystem.component.field

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_check
import app.velor.core.designsystem.resources.ic_recurrence
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource

private const val DISABLED_ALPHA = 0.4f

/**
 * Yes or no field, as wide as its text, to stand beside a [SelectField]. It has the same round check of the statement.
 * [text] stays the same when it is off, and shrinks if it does not fit.
 */
@Composable
fun CheckField(
    modifier: Modifier = Modifier,
    text: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .heightIn(min = VelorTheme.sizing.controlMd)
            .clip(shape)
            .background(colors.surface, shape)
            .border(VelorTheme.stroke.hairline, colors.line, shape)
            .pointerInteraction(shape = shape, enabled = enabled)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(horizontal = VelorTheme.spacing.sm, vertical = VelorTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        CheckMark(checked = checked)
        Text(
            modifier = Modifier.weight(1f, fill = false),
            text = text,
            variant = TextVariant.BodyMedium,
            maxLines = 1,
            shrinkToFit = true,
        )
    }
}

@Composable
private fun CheckMark(checked: Boolean) {
    val colors = VelorTheme.colors
    val look = if (checked) {
        Modifier.background(colors.flowIncome, CircleShape)
    } else {
        Modifier.border(VelorTheme.stroke.hairline, colors.muted, CircleShape)
    }
    Box(modifier = Modifier.size(VelorTheme.sizing.iconMd).then(look), contentAlignment = Alignment.Center) {
        if (checked) {
            Icon(
                modifier = Modifier.size(VelorTheme.sizing.iconSm),
                painter = painterResource(Res.drawable.ic_check),
                contentDescription = null,
                tint = colors.onFlow,
            )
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
            listOf(true, false).forEach { checked ->
                Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                    CheckField(text = "Paguei a 1ª", checked = checked) { }
                    SelectField(
                        modifier = Modifier.weight(1f),
                        label = "Repetição",
                        value = "10× de R$ 900,00",
                        shrinkToFit = true,
                        leading = {
                            Icon(
                                modifier = Modifier.size(VelorTheme.sizing.iconMd),
                                painter = painterResource(Res.drawable.ic_recurrence),
                                contentDescription = null,
                                tint = VelorTheme.colors.ink,
                            )
                        },
                        onClick = { },
                    )
                }
            }
        }
    }
}
