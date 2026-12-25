package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.theme.VelorTheme

private val textHeight = VelorTheme.spacing.md
private val captionHeight = VelorTheme.spacing.sm
private val barHeight = VelorTheme.spacing.xxs
private val nameFractions = listOf(0.62f, 0.48f, 0.7f, 0.54f)
private val balanceWidths = listOf(96.dp, 80.dp, 88.dp, 72.dp)
private val forecastWidth = 104.dp
private val trendWidth = 48.dp

/**
 * The shape of `AccountRow` with its weight bar; [index] picks one of four width presets, so the list does not look
 * uniform.
 */
@Composable
fun AccountRowSkeleton(
    modifier: Modifier = Modifier,
    index: Int = 0,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = VelorTheme.sizing.controlLg)
                .padding(horizontal = VelorTheme.spacing.xxs, vertical = VelorTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            SkeletonSquare(size = SiglaSize.Regular.size, cornerRadius = SiglaSize.Regular.radius)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        SkeletonLine(height = textHeight, widthFraction = nameFractions[index.mod(nameFractions.size)])
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                    ) {
                        SkeletonBox(width = balanceWidths[index.mod(balanceWidths.size)], height = textHeight)
                        SkeletonBox(width = forecastWidth, height = captionHeight)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                ) {
                    SkeletonSquare(size = VelorTheme.sizing.iconSm, cornerRadius = VelorTheme.radius.tiny)
                    SkeletonBox(modifier = Modifier.weight(1f), height = barHeight)
                    SkeletonBox(width = trendWidth, height = captionHeight)
                }
            }
        }
        Divider()
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ShimmerProvider {
            Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
                repeat(3) { AccountRowSkeleton(index = it) }
            }
        }
    }
}
