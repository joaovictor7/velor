package app.velor.core.designsystem.component.chip

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import app.velor.core.designsystem.resources.ic_out_of_calc
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private const val DISABLED_ALPHA = 0.4f

/** Filled chip with an option already picked. Tapping it opens where it is changed; [onClickLabel] says so. */
@Composable
fun OptionChip(
    modifier: Modifier = Modifier,
    text: String,
    icon: DrawableResource,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.full)
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .defaultMinSize(minHeight = VelorTheme.sizing.controlSm)
            .background(colors.surface2, shape)
            .clip(shape)
            .pointerInteraction(shape = shape, enabled = enabled)
            .clickable(enabled = enabled, onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
            .padding(horizontal = VelorTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        Icon(
            modifier = Modifier.size(VelorTheme.sizing.iconSm),
            painter = painterResource(icon),
            contentDescription = null,
            tint = colors.ink,
        )
        Text(text = text, variant = TextVariant.Label, color = colors.ink, maxLines = 1)
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        OptionChip(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            text = "Fora dos cálculos",
            icon = Res.drawable.ic_out_of_calc,
        ) { }
    }
}
