package app.velor.core.designsystem.component.button

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.button.enums.IconButtonStyle
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_close
import app.velor.core.designsystem.resources.ic_search
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource

private const val DISABLED_ALPHA = 0.4f
private const val HOVER_OVERLAY_ALPHA = 0.12f
private val buttonSize = VelorTheme.sizing.controlMd

@Composable
fun IconButton(
    modifier: Modifier = Modifier,
    style: IconButtonStyle = IconButtonStyle.Outlined,
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(style.radius)
    val container = if (style == IconButtonStyle.Filled) colors.primary else colors.surface
    val contentColor = if (style == IconButtonStyle.Filled) colors.onPrimary else colors.ink
    val hover = if (style == IconButtonStyle.Filled) {
        colors.onPrimary.copy(alpha = HOVER_OVERLAY_ALPHA)
    } else {
        colors.surface2
    }
    var boxModifier = modifier
        .alpha(if (enabled) 1f else DISABLED_ALPHA)
        .size(buttonSize)
    boxModifier = if (style == IconButtonStyle.Outlined) {
        boxModifier.background(container, shape).border(VelorTheme.stroke.hairline, colors.line, shape)
    } else {
        boxModifier.background(container, shape)
    }
    Box(
        modifier = boxModifier
            .clip(shape)
            .pointerInteraction(shape = shape, hoverColor = hover, enabled = enabled)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor, content = content)
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Row(modifier = Modifier.size(width = 200.dp, height = 60.dp)) {
            IconButton(onClick = { }) {
                Icon(painter = painterResource(Res.drawable.ic_search), contentDescription = null)
            }
            IconButton(style = IconButtonStyle.Filled, onClick = { }) {
                Icon(painter = painterResource(Res.drawable.ic_close), contentDescription = null)
            }
        }
    }
}
