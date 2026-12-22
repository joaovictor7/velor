package app.velor.core.designsystem.component.chip

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.theme.VelorTheme

private const val DISABLED_ALPHA = 0.4f

/** Outline, size and text shared by the chips that are not a selection. [interaction] makes it clickable. */
@Composable
internal fun ChipFrame(
    modifier: Modifier = Modifier,
    interaction: Modifier,
    text: String,
    filled: Boolean = false,
    enabled: Boolean = true,
    leading: @Composable () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.full)
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .defaultMinSize(minHeight = VelorTheme.sizing.controlSm)
            .background(if (filled) colors.surface2 else Color.Transparent, shape)
            .border(VelorTheme.stroke.hairline, if (filled) colors.surface2 else colors.line, shape)
            .clip(shape)
            .pointerInteraction(shape = shape, enabled = enabled)
            .then(interaction)
            .padding(horizontal = VelorTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        leading()
        Text(text = text, variant = TextVariant.Label, color = colors.ink, maxLines = 1)
    }
}
