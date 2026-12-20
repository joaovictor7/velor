package app.velor.core.designsystem.component.icontile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_lock
import app.velor.core.designsystem.resources.ic_money
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * Rounded square with an icon, for the leading slot of rows; pass a [contentDescription] only when the icon
 * carries a meaning the row text does not.
 */
@Composable
fun IconTile(
    modifier: Modifier = Modifier,
    icon: DrawableResource,
    contentDescription: String? = null,
    tint: Color = Color.Unspecified,
    background: Color = Color.Unspecified,
) {
    val colors = VelorTheme.colors
    Box(
        modifier = modifier
            .size(VelorTheme.sizing.controlSm)
            .background(
                if (background == Color.Unspecified) colors.surface2 else background,
                RoundedCornerShape(VelorTheme.radius.medium),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            modifier = Modifier.size(VelorTheme.sizing.iconMd),
            painter = painterResource(icon),
            contentDescription = contentDescription,
            tint = if (tint == Color.Unspecified) colors.ink else tint,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Row(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            IconTile(icon = Res.drawable.ic_lock)
            IconTile(icon = Res.drawable.ic_money, tint = VelorTheme.colors.flowIncome)
        }
    }
}
