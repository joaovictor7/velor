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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.theme.VelorTheme

private val nameWidth = 128.dp
private val captionWidth = 104.dp
private val kickerWidth = 88.dp
private val amountWidth = 208.dp

/**
 * The top of a detail screen: the large mark with a name and a caption, and the main amount under its label. [spacing]
 * is the space between the two, the same the screen uses.
 */
@Composable
fun DetailHeaderSkeleton(
    modifier: Modifier = Modifier,
    spacing: Dp = VelorTheme.spacing.lg,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
        ) {
            SkeletonSquare(size = SiglaSize.Large.size, cornerRadius = SiglaSize.Large.radius)
            Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                SkeletonBox(width = nameWidth, height = VelorTheme.spacing.lg)
                SkeletonBox(width = captionWidth, height = VelorTheme.spacing.sm)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            SkeletonBox(width = kickerWidth, height = VelorTheme.spacing.sm)
            SkeletonBox(width = amountWidth, height = VelorTheme.spacing.xl)
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ShimmerProvider {
            Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
                DetailHeaderSkeleton()
            }
        }
    }
}
