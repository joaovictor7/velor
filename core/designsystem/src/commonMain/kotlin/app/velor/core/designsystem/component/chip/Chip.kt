package app.velor.core.designsystem.component.chip

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_check
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import androidx.compose.material3.Text as MaterialText

private const val DISABLED_ALPHA = 0.4f
private const val HOVER_OVERLAY_ALPHA = 0.12f
private val chipHeight = VelorTheme.sizing.controlSm
private val chipHorizontalPadding = VelorTheme.spacing.sm

@Composable
fun Chip(
    modifier: Modifier = Modifier,
    text: String,
    selected: Boolean,
    enabled: Boolean = true,
    leadingIcon: DrawableResource? = null,
    iconTint: Color = Color.Unspecified,
    leadingContent: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.full)
    val container = if (selected) colors.primary else Color.Transparent
    val content = if (selected) colors.onPrimary else colors.ink
    val borderColor = if (selected) colors.primary else colors.line
    val hover = if (selected) colors.onPrimary.copy(alpha = HOVER_OVERLAY_ALPHA) else colors.surface2
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .defaultMinSize(minHeight = chipHeight)
            .background(container, shape)
            .border(VelorTheme.stroke.hairline, borderColor, shape)
            .clip(shape)
            .pointerInteraction(shape = shape, hoverColor = hover, enabled = enabled)
            .selectable(selected = selected, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = chipHorizontalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
        ) {
            if (leadingContent != null) {
                leadingContent()
            } else if (leadingIcon != null) {
                Icon(
                    modifier = Modifier.size(VelorTheme.sizing.iconSm),
                    painter = painterResource(leadingIcon),
                    contentDescription = null,
                    tint = if (!selected && iconTint != Color.Unspecified) iconTint else content,
                )
            }
            MaterialText(
                text = text,
                style = VelorTheme.typography.label.copy(fontWeight = FontWeight.Medium),
                color = content,
                maxLines = 1,
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Row(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            Chip(text = "Tudo", selected = true) { }
            Chip(modifier = Modifier.padding(start = VelorTheme.spacing.xs), text = "Entradas", selected = false) { }
            Chip(
                modifier = Modifier.padding(start = VelorTheme.spacing.xs),
                text = "Saídas",
                selected = false,
                leadingIcon = Res.drawable.ic_check,
                iconTint = VelorTheme.colors.flowExpense,
            ) { }
        }
    }
}
