package app.velor.core.designsystem.component.chip

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_more
import app.velor.core.designsystem.resources.ic_recurrence
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * Chip that opens something. With [chosen] it is filled and shows an option already picked, and [onClickLabel] says
 * what tapping it does for the screen reader.
 */
@Composable
fun OptionChip(
    modifier: Modifier = Modifier,
    text: String,
    icon: DrawableResource,
    chosen: Boolean = false,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    onClick: () -> Unit,
) {
    ChipFrame(
        modifier = modifier,
        interaction = Modifier.clickable(
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = Role.Button,
            onClick = onClick,
        ),
        text = text,
        filled = chosen,
        enabled = enabled,
        leading = {
            Icon(
                modifier = Modifier.size(VelorTheme.sizing.iconSm),
                painter = painterResource(icon),
                contentDescription = null,
                tint = VelorTheme.colors.ink,
            )
        },
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Row(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            OptionChip(text = "Anual", icon = Res.drawable.ic_recurrence, chosen = true) { }
            OptionChip(text = "Mais", icon = Res.drawable.ic_more) { }
        }
    }
}
