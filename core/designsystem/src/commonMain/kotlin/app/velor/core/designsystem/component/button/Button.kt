package app.velor.core.designsystem.component.button

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.enums.ButtonSize
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.flow.color
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_check
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private const val DISABLED_ALPHA = 0.4f
private const val DESTRUCTIVE_CONTAINER_ALPHA = 0.12f
private const val HOVER_OVERLAY_ALPHA = 0.12f
private val iconSize = VelorTheme.sizing.iconMd
private val loadingIndicatorSize = VelorTheme.sizing.iconMd
private val loadingIndicatorStroke = VelorTheme.stroke.regular

/** [spokenText] replaces [text] for a screen reader, so that the button has a single name. */
@Composable
fun Button(
    modifier: Modifier = Modifier,
    text: String,
    variant: ButtonVariant = ButtonVariant.Primary,
    size: ButtonSize = ButtonSize.Medium,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: DrawableResource? = null,
    flow: FlowType? = null,
    spokenText: String? = null,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val flowColor = flow?.color()
    val container: Color
    val content: Color
    val hover: Color
    var border: BorderStroke? = null
    when (variant) {
        ButtonVariant.Primary -> {
            container = flowColor ?: colors.primary
            content = if (flowColor != null) colors.onFlow else colors.onPrimary
            hover = content.copy(alpha = HOVER_OVERLAY_ALPHA)
        }
        ButtonVariant.Secondary -> {
            container = colors.surface
            content = colors.ink
            hover = colors.surface2
            border = BorderStroke(VelorTheme.stroke.hairline, colors.line)
        }
        ButtonVariant.Tonal -> {
            container = colors.surface2
            content = colors.ink
            hover = content.copy(alpha = HOVER_OVERLAY_ALPHA)
        }
        ButtonVariant.Ghost -> {
            container = Color.Transparent
            content = colors.accent
            hover = colors.surface2
        }
        ButtonVariant.GhostMuted -> {
            container = Color.Transparent
            content = colors.muted
            hover = colors.surface2
        }
        ButtonVariant.Destructive -> {
            container = colors.expense.copy(alpha = DESTRUCTIVE_CONTAINER_ALPHA)
            content = colors.expense
            hover = colors.expense.copy(alpha = DESTRUCTIVE_CONTAINER_ALPHA)
        }
        ButtonVariant.OutlinedDestructive -> {
            container = Color.Transparent
            content = colors.expense
            hover = colors.expense.copy(alpha = DESTRUCTIVE_CONTAINER_ALPHA)
            border = BorderStroke(VelorTheme.stroke.hairline, colors.line)
        }
        ButtonVariant.GhostDestructive -> {
            container = Color.Transparent
            content = colors.expense
            hover = colors.expense.copy(alpha = DESTRUCTIVE_CONTAINER_ALPHA)
        }
    }
    val shape = RoundedCornerShape(size.radius)
    var boxModifier = modifier
        .alpha(if (enabled) 1f else DISABLED_ALPHA)
        .height(size.height)
        .background(container, shape)
    if (border != null) boxModifier = boxModifier.border(border, shape)
    Box(
        modifier = boxModifier
            .clip(shape)
            .pointerInteraction(shape = shape, hoverColor = hover, enabled = enabled && !loading)
            .clickable(enabled = enabled && !loading, role = Role.Button, onClick = onClick)
            .then(if (spokenText != null) Modifier.semantics { contentDescription = spokenText } else Modifier)
            .padding(horizontal = size.horizontalPadding),
        contentAlignment = Alignment.Center,
    ) {
        val contentModifier = Modifier.alpha(if (loading) 0f else 1f)
        Row(
            modifier = if (spokenText != null) contentModifier.clearAndSetSemantics { } else contentModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            if (icon != null) {
                Icon(
                    modifier = Modifier.size(iconSize),
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = content,
                )
            }
            Text(
                text = text,
                variant = if (size == ButtonSize.Large) TextVariant.Subtitle else TextVariant.Label,
                color = content,
                maxLines = 1,
                shrinkToFit = size == ButtonSize.Compact,
            )
        }
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(loadingIndicatorSize),
                color = content,
                strokeWidth = loadingIndicatorStroke,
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
            ButtonVariant.entries.forEach {
                Button(modifier = Modifier.fillMaxWidth(), text = it.name, variant = it, size = ButtonSize.Large) { }
                Button(text = it.name, variant = it) { }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                listOf(
                    "Edit" to ButtonVariant.Tonal,
                    "Duplicate" to ButtonVariant.Tonal,
                    "Delete" to ButtonVariant.OutlinedDestructive,
                ).forEach { (text, variant) ->
                    Button(
                        modifier = Modifier.weight(1f),
                        text = text,
                        variant = variant,
                        size = ButtonSize.Compact,
                        icon = Res.drawable.ic_check,
                    ) { }
                }
            }
            Button(modifier = Modifier.fillMaxWidth(), text = "Icon", icon = Res.drawable.ic_check) { }
            FlowType.entries.forEach {
                Button(modifier = Modifier.fillMaxWidth(), text = it.name, size = ButtonSize.Large, flow = it) { }
            }
            Button(modifier = Modifier.fillMaxWidth(), text = "Loading", size = ButtonSize.Large, loading = true) { }
            Button(modifier = Modifier.fillMaxWidth(), text = "Disabled", size = ButtonSize.Large, enabled = false) { }
        }
    }
}
