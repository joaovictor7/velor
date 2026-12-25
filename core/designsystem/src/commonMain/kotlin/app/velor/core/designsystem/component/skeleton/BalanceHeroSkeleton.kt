package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowWidthClass

private const val DIVIDER_ALPHA = 0.16f
private const val RULER_DAYS = 31
private val busyDays = mapOf(9 to 0.3f, 12 to 0.8f, 18 to 0.4f, 25 to 0.2f, 31 to 1f)
private val sideBySideMinWidth = VelorTheme.sizing.maxWidthFormNarrow * 2
private val headerGap = VelorTheme.spacing.sm
private val flowGap = VelorTheme.spacing.xs
private val freePerDayTopPadding = VelorTheme.spacing.md
private val kickerHeight = VelorTheme.spacing.sm
private val balanceWidth = 220.dp
private val balanceHeight = VelorTheme.spacing.xl
private val rulerHeight = VelorTheme.sizing.controlSm
private val tickGap = VelorTheme.spacing.xxs
private val tickMinHeight = VelorTheme.spacing.xxs
private val tickHeightRange = VelorTheme.spacing.lg
private val tickShape = RoundedCornerShape(VelorTheme.radius.tiny)
private val rulerEndWidth = VelorTheme.spacing.md
private val flowValueHeight = VelorTheme.spacing.md
private val flowTrackHeight = VelorTheme.spacing.xs

/** The shape of `BalanceHero`, with the same meaning for [wide]; [showRuler] reserves the month ruler. */
@Composable
fun BalanceHeroSkeleton(
    modifier: Modifier = Modifier,
    showRuler: Boolean = true,
    wide: Boolean = LocalWindowWidthClass.current == WindowWidthClass.Expanded,
) {
    BoxWithConstraints(modifier = modifier) {
        if (wide && maxWidth >= sideBySideMinWidth) {
            HeroCard(contentPadding = PaddingValues(VelorTheme.spacing.xl), spacing = VelorTheme.spacing.lg) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.lg),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    BalanceSkeleton(modifier = Modifier.weight(1f))
                    FlowsSkeleton(modifier = Modifier.width(VelorTheme.sizing.maxWidthFormNarrow))
                }
                if (showRuler) RulerSkeleton()
                FreePerDaySkeleton()
            }
        } else {
            HeroCard {
                BalanceSkeleton()
                if (showRuler) RulerSkeleton()
                FlowsSkeleton()
                FreePerDaySkeleton()
            }
        }
    }
}

@Composable
private fun BalanceSkeleton(modifier: Modifier = Modifier) {
    val tone = SkeletonTone.OnHero
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(headerGap)) {
        SkeletonBox(width = 110.dp, height = kickerHeight, tone = tone)
        SkeletonBox(
            width = balanceWidth,
            height = balanceHeight,
            shape = RoundedCornerShape(VelorTheme.radius.small),
            tone = tone,
        )
    }
}

@Composable
private fun FlowsSkeleton(modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(flowGap)) {
        FlowSkeleton(labelWidth = 50.dp, valueWidth = 110.dp)
        FlowSkeleton(labelWidth = 40.dp, valueWidth = 96.dp)
    }
}

@Composable
private fun FreePerDaySkeleton() {
    Column(modifier = Modifier.fillMaxWidth()) {
        Divider(color = VelorTheme.colors.onHero.copy(alpha = DIVIDER_ALPHA))
        Column(
            modifier = Modifier.padding(top = freePerDayTopPadding),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            PairSkeleton(startWidth = 90.dp, endWidth = 120.dp, endHeight = VelorTheme.spacing.lg)
            PairSkeleton(startWidth = 104.dp, endWidth = 80.dp, endHeight = kickerHeight)
        }
    }
}

/** One bar per day over the first day, today and the last day, as `MonthRuler`. */
@Composable
private fun RulerSkeleton() {
    val tone = SkeletonTone.OnHero
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(rulerHeight),
            horizontalArrangement = Arrangement.spacedBy(tickGap),
            verticalAlignment = Alignment.Bottom,
        ) {
            for (day in 1..RULER_DAYS) {
                SkeletonBox(
                    modifier = Modifier.weight(1f),
                    height = tickMinHeight + tickHeightRange * (busyDays[day] ?: 0f),
                    shape = tickShape,
                    tone = tone,
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SkeletonBox(width = rulerEndWidth, height = kickerHeight, tone = tone)
            SkeletonBox(width = 130.dp, height = kickerHeight, tone = tone)
            SkeletonBox(width = rulerEndWidth, height = kickerHeight, tone = tone)
        }
    }
}

@Composable
private fun PairSkeleton(startWidth: Dp, endWidth: Dp, endHeight: Dp) {
    val tone = SkeletonTone.OnHero
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkeletonBox(width = startWidth, height = kickerHeight, tone = tone)
        SkeletonBox(width = endWidth, height = endHeight, tone = tone)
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
