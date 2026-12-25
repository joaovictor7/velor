package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.theme.VelorTheme

private val textFractions = listOf(0.46f, 0.32f, 0.54f, 0.4f)

/**
 * The shape of `InfoRow` without its label, and of a one-line `ListRow` with an icon; [withChevron] reserves the
 * arrow at the end. [index] picks one of four text widths.
 */
@Composable
fun InfoRowSkeleton(
    modifier: Modifier = Modifier,
    index: Int = 0,
    withChevron: Boolean = false,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = VelorTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            SkeletonSquare(size = VelorTheme.sizing.controlSm, cornerRadius = VelorTheme.radius.medium)
            Box(modifier = Modifier.weight(1f)) {
                SkeletonLine(
                    height = VelorTheme.spacing.md,
                    widthFraction = textFractions[index.mod(textFractions.size)],
                )
            }
            if (withChevron) SkeletonSquare(size = VelorTheme.sizing.iconSm, cornerRadius = VelorTheme.radius.tiny)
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
                repeat(2) { InfoRowSkeleton(index = it) }
                InfoRowSkeleton(index = 2, withChevron = true)
            }
        }
    }
}
