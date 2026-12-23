package app.velor.core.designsystem.component.switches

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.theme.VelorTheme

private const val DISABLED_ALPHA = 0.4f
private val trackWidth = VelorTheme.sizing.controlMd
private val trackHeight = VelorTheme.sizing.controlXs
private val thumbSize = VelorTheme.sizing.iconLg
private val thumbInset = VelorTheme.spacing.xxs

@Composable
fun Switch(
    modifier: Modifier = Modifier,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = VelorTheme.colors
    val trackColor by animateColorAsState(if (checked) colors.primary else colors.line)
    val thumbColor by animateColorAsState(if (checked) colors.onPrimary else colors.surface)
    val thumbOffset by animateDpAsState(if (checked) trackWidth - thumbSize - thumbInset * 2 else 0.dp)
    val shape = RoundedCornerShape(VelorTheme.radius.full)
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .size(trackWidth, trackHeight)
            .background(trackColor, shape)
            .clip(shape)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(thumbInset),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(x = thumbOffset.roundToPx(), y = 0) }
                .size(thumbSize)
                .background(thumbColor, CircleShape)
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        var checked by remember { mutableStateOf(true) }
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            Switch(checked = checked) { checked = it }
            Switch(modifier = Modifier.padding(top = VelorTheme.spacing.xs), checked = false) { }
        }
    }
}
