package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
private val headerGap = 10.dp
private val flowGap = 8.dp
private val freePerDayTopPadding = 14.dp
private val kickerHeight = 10.dp
private val balanceWidth = 220.dp
private val balanceHeight = 34.dp
private val rulerHeight = 24.dp
private val rulerShape = RoundedCornerShape(6.dp)
private val flowValueHeight = 16.dp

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
        Column(modifier = Modifier.fillMaxWidth()) {
            Divider(color = colors.onHero.copy(alpha = DIVIDER_ALPHA))
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = freePerDayTopPadding),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkeletonBox(width = 90.dp, height = kickerHeight, tone = tone)
                SkeletonBox(width = 120.dp, height = 20.dp, tone = tone)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.medium)) {
            FlowSkeleton(modifier = Modifier.weight(1f), labelWidth = 50.dp, valueWidth = 110.dp)
            FlowSkeleton(modifier = Modifier.weight(1f), labelWidth = 40.dp, valueWidth = 96.dp)
        }
    }
}

@Composable
private fun FlowSkeleton(
    modifier: Modifier,
    labelWidth: Dp,
    valueWidth: Dp,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(flowGap)) {
        SkeletonBox(width = labelWidth, height = kickerHeight, tone = SkeletonTone.OnHero)
        SkeletonBox(width = valueWidth, height = flowValueHeight, tone = SkeletonTone.OnHero)
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ShimmerProvider {
            Column(modifier = Modifier.padding(VelorTheme.spacing.semiLarge)) {
                BalanceHeroSkeleton()
            }
        }
    }
}
