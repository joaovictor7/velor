package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.theme.VelorTheme

private val nameFractions = listOf(0.46f, 0.32f, 0.54f, 0.4f)

/**
 * The shape of a category in its list: the badge beside a `ListRow` with an arrow, so the line starts under the name.
 * [index] picks one of four name widths.
 */
@Composable
fun CategoryRowSkeleton(
    modifier: Modifier = Modifier,
    index: Int = 0,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = VelorTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        SkeletonSquare(size = SiglaSize.Regular.size, cornerRadius = SiglaSize.Regular.radius)
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = VelorTheme.sizing.controlLg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    SkeletonLine(
                        height = VelorTheme.spacing.md,
                        widthFraction = nameFractions[index.mod(nameFractions.size)],
                    )
                }
                SkeletonSquare(size = VelorTheme.sizing.iconSm, cornerRadius = VelorTheme.radius.tiny)
            }
            Divider()
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ShimmerProvider {
            Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
                repeat(3) { CategoryRowSkeleton(index = it) }
            }
        }
    }
}
