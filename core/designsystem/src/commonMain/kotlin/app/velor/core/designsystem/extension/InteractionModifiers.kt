package app.velor.core.designsystem.extension

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.theme.VelorTheme

private val focusRingWidth = 2.dp

/** Fills the element with [color] while the pointer hovers it. Place it after the background, before the click. */
@Composable
fun Modifier.hoverHighlight(
    shape: Shape = RoundedCornerShape(VelorTheme.radius.medium),
    color: Color = VelorTheme.colors.surface2,
    enabled: Boolean = true,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val hovered = source.collectIsHoveredAsState()
    return this
        .hoverable(interactionSource = source, enabled = enabled)
        .drawBehind {
            if (hovered.value) drawOutline(shape.createOutline(size, layoutDirection, this), color)
        }
}

fun Modifier.pointerHand(enabled: Boolean = true): Modifier =
    if (enabled) pointerHoverIcon(PointerIcon.Hand) else this

/** Draws a 2dp accent ring inside the element while it, or a child, holds focus from the keyboard. */
@Composable
fun Modifier.focusRing(
    shape: Shape = RoundedCornerShape(VelorTheme.radius.medium),
    enabled: Boolean = true,
): Modifier {
    var focused by remember { mutableStateOf(false) }
    val inputMode = LocalInputModeManager.current
    val color = VelorTheme.colors.accent
    return this
        .onFocusChanged { focused = it.hasFocus }
        .drawWithContent {
            drawContent()
            if (enabled && focused && inputMode.inputMode == InputMode.Keyboard) {
                drawOutline(
                    outline = shape.createOutline(size, layoutDirection, this),
                    color = color,
                    style = Stroke(width = focusRingWidth.toPx() * 2),
                )
            }
        }
}

/** Hover highlight, hand cursor and keyboard focus ring in one call, for clickable elements. */
@Composable
fun Modifier.pointerInteraction(
    shape: Shape = RoundedCornerShape(VelorTheme.radius.medium),
    hoverColor: Color = VelorTheme.colors.surface2,
    enabled: Boolean = true,
): Modifier = this
    .hoverHighlight(shape = shape, color = hoverColor, enabled = enabled)
    .focusRing(shape = shape, enabled = enabled)
    .pointerHand(enabled = enabled)
