package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.theme.VelorTheme

private val titleHeight = VelorTheme.spacing.md
private val subtitleHeight = VelorTheme.spacing.sm
private val titleFractions = listOf(0.46f, 0.32f, 0.54f, 0.4f)
private val subtitleFractions = listOf(0.62f, 0.7f, 0.56f, 0.66f)

@Composable
fun ListRowSkeleton(
    modifier: Modifier = Modifier,
    index: Int = 0,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = VelorTheme.sizing.controlLg)
                .padding(vertical = VelorTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            SkeletonSquare(size = VelorTheme.sizing.controlSm, cornerRadius = VelorTheme.radius.medium)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                SkeletonLine(height = titleHeight, widthFraction = titleFractions[index.mod(titleFractions.size)])
                SkeletonLine(
                    height = subtitleHeight,
                    widthFraction = subtitleFractions[index.mod(subtitleFractions.size)],
                )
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
                repeat(3) { ListRowSkeleton(index = it) }
            }
        }
    }
}
