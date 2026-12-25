package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.theme.VelorTheme

private val labelWidth = 72.dp
private val amountWidth = 104.dp
private val noteWidth = 56.dp

/** The shape of `AmountPair`; [startNote] and [endNote] reserve the line under each amount. */
@Composable
fun AmountPairSkeleton(
    modifier: Modifier = Modifier,
    startNote: Boolean = false,
    endNote: Boolean = false,
) {
    val colors = VelorTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .border(VelorTheme.stroke.hairline, colors.line, RoundedCornerShape(VelorTheme.radius.large)),
    ) {
        PairCellSkeleton(modifier = Modifier.weight(1f), note = startNote)
        Spacer(modifier = Modifier.fillMaxHeight().width(VelorTheme.stroke.hairline).background(colors.line))
        PairCellSkeleton(modifier = Modifier.weight(1f), note = endNote)
    }
}

@Composable
private fun PairCellSkeleton(modifier: Modifier, note: Boolean) {
    Column(
        modifier = modifier.padding(horizontal = VelorTheme.spacing.md, vertical = VelorTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        SkeletonBox(width = labelWidth, height = VelorTheme.spacing.sm)
        SkeletonBox(width = amountWidth, height = VelorTheme.spacing.md)
        if (note) SkeletonBox(width = noteWidth, height = VelorTheme.spacing.sm)
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ShimmerProvider {
            Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
                AmountPairSkeleton(startNote = true)
            }
        }
    }
}
