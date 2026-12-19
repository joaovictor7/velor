package app.velor.core.designsystem.component.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.theme.VelorTheme

private val barHeight = VelorTheme.spacing.sm
private val segmentGap = VelorTheme.spacing.xxs
private val barRadius = VelorTheme.radius.small

@Immutable
class SplitSegment(val weight: Float, val color: Color)

@Composable
fun splitSegmentColor(strength: Float): Color =
    lerp(VelorTheme.colors.surface, VelorTheme.colors.primary, strength.coerceIn(0f, 1f))

@Composable
fun SplitBar(
    modifier: Modifier = Modifier,
    segments: List<SplitSegment>,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .clip(RoundedCornerShape(barRadius)),
        horizontalArrangement = Arrangement.spacedBy(segmentGap),
    ) {
        segments.filter { it.weight > 0f }.forEach {
            Box(modifier = Modifier.weight(it.weight).fillMaxHeight().background(it.color))
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            SplitBar(
                segments = listOf(
                    SplitSegment(25f, splitSegmentColor(1f)),
                    SplitSegment(23f, splitSegmentColor(0.7f)),
                    SplitSegment(21f, splitSegmentColor(0.46f)),
                    SplitSegment(31f, splitSegmentColor(0.24f)),
                ),
            )
        }
    }
}
