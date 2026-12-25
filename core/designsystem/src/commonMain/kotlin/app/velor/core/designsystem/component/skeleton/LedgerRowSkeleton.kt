package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
private val logoSize = VelorTheme.sizing.iconSm
private val payColumn = VelorTheme.sizing.controlMd
private val payCircle = VelorTheme.sizing.iconMd
private val titleHeight = VelorTheme.spacing.sm
private val metaHeight = VelorTheme.spacing.sm
private val amountHeight = VelorTheme.spacing.md
private val titleFractions = listOf(0.58f, 0.44f, 0.66f, 0.5f, 0.38f, 0.62f, 0.47f)
private val metaFractions = listOf(0.34f, 0.28f, 0.4f, 0.22f, 0.31f, 0.36f, 0.26f)
private val amountWidths = listOf(64.dp, 72.dp, 56.dp, 80.dp, 60.dp, 70.dp, 52.dp)

/**
 * [index] picks one of seven width presets, so a list of skeleton rows does not look uniform. The shape follows
 * `LedgerRow`: mark, title, supporting line with a small logo, amount and the free pay
 * column; [divider] false drops the line under the row.
 */
@Composable
fun LedgerRowSkeleton(
    modifier: Modifier = Modifier,
    index: Int = 0,
    divider: Boolean = true,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = rowHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(vertical = rowVerticalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
            ) {
                SkeletonSquare(size = SiglaSize.Regular.size, cornerRadius = SiglaSize.Regular.radius)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(textGap)) {
                    SkeletonLine(height = titleHeight, widthFraction = titleFractions[index.mod(titleFractions.size)])
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
                    ) {
                        SkeletonSquare(size = logoSize, cornerRadius = VelorTheme.radius.tiny)
                        SkeletonLine(
                            modifier = Modifier.weight(1f),
                            height = metaHeight,
                            widthFraction = metaFractions[index.mod(metaFractions.size)],
                        )
                    }
                }
                SkeletonBox(width = amountWidths[index.mod(amountWidths.size)], height = amountHeight)
            }
            Box(modifier = Modifier.size(payColumn), contentAlignment = Alignment.Center) {
                SkeletonCircle(size = payCircle)
            }
        }
        if (divider) Divider()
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
