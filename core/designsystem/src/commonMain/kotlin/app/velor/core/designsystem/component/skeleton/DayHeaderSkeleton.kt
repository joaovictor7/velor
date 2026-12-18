package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.theme.VelorTheme

private val headerHorizontalPadding = VelorTheme.spacing.xxs
private val headerTopPadding = VelorTheme.spacing.md
private val headerBottomPadding = VelorTheme.spacing.xs
private val labelWidth = 70.dp
private val totalWidth = 80.dp
private val lineHeight = VelorTheme.spacing.sm

@Composable
fun DayHeaderSkeleton(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = headerHorizontalPadding,
                    end = headerHorizontalPadding,
                    top = headerTopPadding,
                    bottom = headerBottomPadding,
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SkeletonBox(width = labelWidth, height = lineHeight)
            SkeletonBox(width = totalWidth, height = lineHeight)
        }
        Divider()
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ShimmerProvider {
            DayHeaderSkeleton()
        }
    }
}
