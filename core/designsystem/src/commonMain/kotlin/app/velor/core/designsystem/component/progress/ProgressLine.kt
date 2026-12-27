package app.velor.core.designsystem.component.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.chart.growRight
import app.velor.core.designsystem.component.chart.rememberEntryScale
import app.velor.core.designsystem.component.progress.enums.ProgressThickness
import app.velor.core.designsystem.theme.VelorTheme

/**
 * Horizontal bar filled up to [fraction] (clamped to 0..1).
 * [description] is read by screen readers along with the progress.
 * [animateEntry] makes the bar grow from the start when it appears.
 */
@Composable
fun ProgressLine(
    modifier: Modifier = Modifier,
    fraction: Float,
    thickness: ProgressThickness = ProgressThickness.Thin,
    color: Color = Color.Unspecified,
    trackColor: Color = Color.Unspecified,
    description: String? = null,
    animateEntry: Boolean = false,
) {
    val colors = VelorTheme.colors
    val value = clampFraction(fraction)
    val scale = rememberEntryScale(animate = animateEntry)
    val barHeight = if (thickness == ProgressThickness.Thin) VelorTheme.spacing.xxs else VelorTheme.spacing.xs
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                if (description != null) contentDescription = description
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .clip(RoundedCornerShape(VelorTheme.radius.full))
                .background(if (trackColor == Color.Unspecified) colors.line else trackColor),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(value)
                    .fillMaxHeight()
                    .growRight(scale)
                    .background(if (color == Color.Unspecified) colors.muted else color),
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
        ) {
            ProgressLine(fraction = 0.4f)
            ProgressLine(fraction = 0.7f, thickness = ProgressThickness.Regular, color = VelorTheme.colors.flowIncome)
            ProgressLine(fraction = 0.6f, thickness = ProgressThickness.Regular)
        }
    }
}
