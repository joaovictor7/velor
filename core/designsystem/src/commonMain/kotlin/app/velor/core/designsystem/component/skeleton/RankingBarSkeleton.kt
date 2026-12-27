package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.theme.VelorTheme

private val rowVerticalPadding = VelorTheme.spacing.xs
private val sectionGap = VelorTheme.spacing.xs
private val iconGap = VelorTheme.spacing.sm
private val textHeight = VelorTheme.spacing.sm
private val valueWidth = 70.dp
private val deltaWidth = 40.dp
private val deltaColumn = VelorTheme.sizing.deltaWidth
private val trackHeight = VelorTheme.spacing.xs
private val trackShape = RoundedCornerShape(VelorTheme.radius.tiny)
private val nameFractions = listOf(0.38f, 0.3f, 0.46f, 0.26f, 0.34f)

/**
 * [index] picks one of five name widths, so a list of skeleton bars does not look uniform. [withIcon] reserves the
 * leading tile of a bar that has an icon, and [withDelta] the change at the end of the track.
 */
@Composable
fun RankingBarSkeleton(
    modifier: Modifier = Modifier,
    index: Int = 0,
    withIcon: Boolean = false,
    withDelta: Boolean = false,
) {
    val bar: @Composable (Modifier) -> Unit = { barModifier ->
        Column(modifier = barModifier, verticalArrangement = Arrangement.spacedBy(sectionGap)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SkeletonLine(height = textHeight, widthFraction = nameFractions[index.mod(nameFractions.size)])
                SkeletonBox(width = valueWidth, height = textHeight)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
            ) {
                SkeletonBox(modifier = Modifier.weight(1f), height = trackHeight, shape = trackShape)
                if (withDelta) {
                    Box(modifier = Modifier.width(deltaColumn), contentAlignment = Alignment.CenterEnd) {
                        SkeletonBox(width = deltaWidth, height = textHeight)
                    }
                }
            }
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = rowVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(iconGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (withIcon) {
            SkeletonBox(
                width = VelorTheme.sizing.controlSm,
                height = VelorTheme.sizing.controlSm,
                shape = RoundedCornerShape(VelorTheme.radius.medium),
            )
        }
        bar(Modifier.weight(1f))
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ShimmerProvider {
            Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
                repeat(3) { RankingBarSkeleton(index = it) }
                RankingBarSkeleton(withIcon = true, withDelta = true)
            }
        }
    }
}
