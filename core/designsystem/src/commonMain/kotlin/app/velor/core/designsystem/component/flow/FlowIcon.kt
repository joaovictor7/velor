package app.velor.core.designsystem.component.flow

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource

/**
 * Arrow in a circle that marks a movement type; pass a null [contentDescription] when the type is written
 * beside it.
 */
@Composable
fun FlowIcon(
    modifier: Modifier = Modifier,
    flow: FlowType,
    size: Dp = VelorTheme.sizing.iconMd,
    contentDescription: String? = flow.label(),
    tint: Color = Color.Unspecified,
) {
    Icon(
        modifier = modifier.size(size),
        painter = painterResource(flow.icon),
        contentDescription = contentDescription,
        tint = if (tint == Color.Unspecified) flow.color() else tint,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
            FlowType.entries.forEach { FlowIcon(flow = it) }
        }
    }
}
