package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.theme.VelorTheme

private val chipGap = VelorTheme.spacing.xs
private val chipHeight = VelorTheme.sizing.controlSm
private val defaultChipWidths = listOf(64.dp, 84.dp, 72.dp, 60.dp)

@Composable
fun ChipRowSkeleton(
    modifier: Modifier = Modifier,
    chipWidths: List<Dp> = defaultChipWidths,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(chipGap)) {
        chipWidths.forEach { width ->
            SkeletonBox(width = width, height = chipHeight, shape = RoundedCornerShape(VelorTheme.radius.full))
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ShimmerProvider {
            ChipRowSkeleton()
        }
    }
}
