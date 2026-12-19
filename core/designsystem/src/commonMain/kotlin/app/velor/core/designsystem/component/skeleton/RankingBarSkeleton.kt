package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.theme.VelorTheme

private val rowVerticalPadding = VelorTheme.spacing.xs
private val sectionGap = VelorTheme.spacing.xs
private val textHeight = VelorTheme.spacing.sm
private val valueWidth = 70.dp
private val trackHeight = VelorTheme.spacing.xs
private val trackShape = RoundedCornerShape(VelorTheme.radius.tiny)
private val nameFractions = listOf(0.38f, 0.3f, 0.46f, 0.26f, 0.34f)

/** [index] picks one of five name widths, so a list of skeleton bars does not look uniform. */
@Composable
fun RankingBarSkeleton(
    modifier: Modifier = Modifier,
    index: Int = 0,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = rowVerticalPadding),
        verticalArrangement = Arrangement.spacedBy(sectionGap),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SkeletonLine(height = textHeight, widthFraction = nameFractions[index.mod(nameFractions.size)])
            SkeletonBox(width = valueWidth, height = textHeight)
        }
        SkeletonBox(height = trackHeight, shape = trackShape)
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ShimmerProvider {
            Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
                repeat(3) { RankingBarSkeleton(index = it) }
            }
        }
    }
}
