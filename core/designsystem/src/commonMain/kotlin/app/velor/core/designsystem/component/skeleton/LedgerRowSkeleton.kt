package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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

private val rowHorizontalPadding = VelorTheme.spacing.xxs
private val rowVerticalPadding = VelorTheme.spacing.sm
private val textGap = VelorTheme.spacing.xs
private val titleHeight = VelorTheme.spacing.sm
private val metaHeight = VelorTheme.spacing.sm
private val amountHeight = VelorTheme.spacing.md
private val titleFractions = listOf(0.58f, 0.44f, 0.66f, 0.5f, 0.38f, 0.62f, 0.47f)
private val metaFractions = listOf(0.34f, 0.28f, 0.4f, 0.22f, 0.31f, 0.36f, 0.26f)
private val amountWidths = listOf(64.dp, 72.dp, 56.dp, 80.dp, 60.dp, 70.dp, 52.dp)

/** [index] picks one of seven width presets, so a list of skeleton rows does not look uniform. */
@Composable
fun LedgerRowSkeleton(
    modifier: Modifier = Modifier,
    index: Int = 0,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = rowHorizontalPadding, vertical = rowVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            SkeletonSquare(size = SiglaSize.Regular.size, cornerRadius = SiglaSize.Regular.radius)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(textGap)) {
                SkeletonLine(height = titleHeight, widthFraction = titleFractions[index.mod(titleFractions.size)])
                SkeletonLine(height = metaHeight, widthFraction = metaFractions[index.mod(metaFractions.size)])
            }
            SkeletonBox(width = amountWidths[index.mod(amountWidths.size)], height = amountHeight)
        }
        Divider()
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ShimmerProvider {
            Column {
                repeat(4) { LedgerRowSkeleton(index = it) }
            }
        }
    }
}
