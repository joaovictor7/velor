package app.velor.core.designsystem.component.pace

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.pace.enums.Pace
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.pace_attention
import app.velor.core.designsystem.resources.pace_calm
import app.velor.core.designsystem.resources.pace_tight
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

private const val EMPTY_SEGMENT_ALPHA = 0.2f
private const val SEGMENTS = 3
private val segmentWidth = VelorTheme.spacing.md
private val segmentHeight = VelorTheme.spacing.xxs

/** Three segments and a word for how the free amount per day compares with the spend; made for the dark hero. */
@Composable
fun PaceIndicator(
    modifier: Modifier = Modifier,
    pace: Pace,
) {
    val colors = VelorTheme.colors
    val color = when (pace) {
        Pace.Calm -> colors.heroIncome
        Pace.Attention -> colors.heroWarning
        Pace.Tight -> colors.heroDanger
    }
    val filled = when (pace) {
        Pace.Calm -> SEGMENTS
        Pace.Attention -> 2
        Pace.Tight -> 1
    }
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
            repeat(SEGMENTS) { index ->
                Box(
                    modifier = Modifier
                        .width(segmentWidth)
                        .height(segmentHeight)
                        .background(
                            if (index < filled) color else colors.onHero.copy(alpha = EMPTY_SEGMENT_ALPHA),
                            RoundedCornerShape(VelorTheme.radius.full),
                        ),
                )
            }
        }
        Text(
            text = stringResource(
                when (pace) {
                    Pace.Calm -> Res.string.pace_calm
                    Pace.Attention -> Res.string.pace_attention
                    Pace.Tight -> Res.string.pace_tight
                },
            ),
            variant = TextVariant.Caption,
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.background(VelorTheme.colors.hero).padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            Pace.entries.forEach { PaceIndicator(pace = it) }
        }
    }
}
