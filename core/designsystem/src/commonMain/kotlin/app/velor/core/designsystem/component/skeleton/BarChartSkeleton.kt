package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.theme.VelorTheme

private val barWidth = VelorTheme.spacing.lg
private val barGap = VelorTheme.spacing.xxs
private val groupGap = VelorTheme.spacing.sm
private val labelWidth = VelorTheme.spacing.xl
private val barFractions = listOf(0.75f, 0.48f, 0.64f, 0.7f, 0.88f, 0.42f)

/** The shape of `BarChart`, with the same meaning for [height] and [wideBars]; the bars take preset heights. */
@Composable
fun BarChartSkeleton(
    modifier: Modifier = Modifier,
    groups: Int,
    barsPerGroup: Int = 1,
    height: Dp,
    wideBars: Boolean = false,
) {
    val shape = RoundedCornerShape(topStart = VelorTheme.radius.small, topEnd = VelorTheme.radius.small)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().height(height),
                horizontalArrangement = Arrangement.spacedBy(groupGap),
                verticalAlignment = Alignment.Bottom,
            ) {
                repeat(groups) { group ->
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(barGap, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        repeat(barsPerGroup) { bar ->
                            SkeletonBox(
                                modifier = if (wideBars) Modifier.weight(1f) else Modifier,
                                width = if (wideBars) Dp.Unspecified else barWidth,
                                height = height * barFractions[(group * barsPerGroup + bar).mod(barFractions.size)],
                                shape = shape,
                            )
                        }
                    }
                }
            }
            Divider()
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(groupGap)) {
            repeat(groups) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    SkeletonBox(width = labelWidth, height = VelorTheme.spacing.sm)
                }
            }
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ShimmerProvider {
            Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
                BarChartSkeleton(groups = 3, barsPerGroup = 2, height = VelorTheme.sizing.barHeight)
                BarChartSkeleton(groups = 6, height = VelorTheme.sizing.barHeight, wideBars = true)
            }
        }
    }
}
