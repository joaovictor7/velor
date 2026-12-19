package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.hero.HeroCard
import app.velor.core.designsystem.component.skeleton.enums.SkeletonTone
import app.velor.core.designsystem.theme.VelorTheme

private const val DIVIDER_ALPHA = 0.16f
private val headerGap = VelorTheme.spacing.sm
private val flowGap = VelorTheme.spacing.xs
private val freePerDayTopPadding = VelorTheme.spacing.md
private val kickerHeight = VelorTheme.spacing.sm
private val balanceWidth = 220.dp
private val balanceHeight = VelorTheme.spacing.xl
private val rulerHeight = VelorTheme.spacing.lg
private val rulerShape = RoundedCornerShape(VelorTheme.radius.small)
private val flowValueHeight = VelorTheme.spacing.md
private val flowTrackHeight = VelorTheme.spacing.xs

@Composable
fun BalanceHeroSkeleton(
    modifier: Modifier = Modifier,
    showRuler: Boolean = true,
) {
    val colors = VelorTheme.colors
    val tone = SkeletonTone.OnHero
    HeroCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(headerGap)) {
            SkeletonBox(width = 110.dp, height = kickerHeight, tone = tone)
            SkeletonBox(
                width = balanceWidth,
                height = balanceHeight,
                shape = RoundedCornerShape(VelorTheme.radius.small),
                tone = tone,
            )
        }
        if (showRuler) SkeletonBox(height = rulerHeight, shape = rulerShape, tone = tone)
        Column(verticalArrangement = Arrangement.spacedBy(flowGap)) {
            FlowSkeleton(labelWidth = 50.dp, valueWidth = 110.dp)
            FlowSkeleton(labelWidth = 40.dp, valueWidth = 96.dp)
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            Divider(color = colors.onHero.copy(alpha = DIVIDER_ALPHA))
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = freePerDayTopPadding),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkeletonBox(width = 90.dp, height = kickerHeight, tone = tone)
                SkeletonBox(width = 120.dp, height = VelorTheme.spacing.lg, tone = tone)
            }
        }
    }
}

@Composable
private fun FlowSkeleton(
    labelWidth: Dp,
    valueWidth: Dp,
) {
    val tone = SkeletonTone.OnHero
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(flowGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkeletonBox(
            width = VelorTheme.sizing.iconMd,
            height = VelorTheme.sizing.iconMd,
            shape = CircleShape,
            tone = tone,
        )
        SkeletonBox(width = labelWidth, height = kickerHeight, tone = tone)
        SkeletonBox(modifier = Modifier.weight(1f), height = flowTrackHeight, shape = CircleShape, tone = tone)
        SkeletonBox(width = valueWidth, height = flowValueHeight, tone = tone)
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ShimmerProvider {
            Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
                BalanceHeroSkeleton()
            }
        }
    }
}
