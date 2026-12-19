package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.theme.VelorTheme

private val headerHeight = VelorTheme.sizing.controlMd
private val actionsGap = VelorTheme.spacing.xs
private val actionSize = VelorTheme.sizing.controlMd
private val titleHeight = VelorTheme.spacing.lg
private val titleShape = RoundedCornerShape(VelorTheme.radius.small)
private val defaultTitleWidth = 120.dp

@Composable
fun ScreenHeaderSkeleton(
    modifier: Modifier = Modifier,
    titleWidth: Dp = defaultTitleWidth,
    actionsCount: Int = 2,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(headerHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        SkeletonBox(width = titleWidth, height = titleHeight, shape = titleShape)
        Row(horizontalArrangement = Arrangement.spacedBy(actionsGap)) {
            repeat(actionsCount) { SkeletonSquare(size = actionSize) }
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ShimmerProvider {
            ScreenHeaderSkeleton()
        }
    }
}
