package app.velor.core.designsystem.component.chip

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_check
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource

/** Yes or no chip with the same round check of the statement. [text] stays the same when it is off. */
@Composable
fun CheckChip(
    modifier: Modifier = Modifier,
    text: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    ChipFrame(
        modifier = modifier,
        interaction = Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Checkbox,
            onValueChange = onCheckedChange,
        ),
        text = text,
        enabled = enabled,
        leading = { CheckMark(checked = checked) },
    )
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
        Row(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            CheckChip(text = "Já paguei", checked = true) { }
            CheckChip(text = "Já paguei", checked = false) { }
        }
    }
}
