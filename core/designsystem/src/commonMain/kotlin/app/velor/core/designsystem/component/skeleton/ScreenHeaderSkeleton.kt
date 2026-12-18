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

private val headerHeight = 44.dp
private val actionsGap = 6.dp
private val actionSize = 44.dp
private val titleHeight = 24.dp
private val titleShape = RoundedCornerShape(8.dp)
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
