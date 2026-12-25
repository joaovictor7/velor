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

private val numberWidth = SiglaSize.Regular.size
private val weekdayWidths = listOf(56.dp, 80.dp, 64.dp)
private val totalWidth = 72.dp

/** The shape of `DayHeader`; [index] picks one of three weekday widths, so the days do not look uniform. */
@Composable
fun DayHeaderSkeleton(
    modifier: Modifier = Modifier,
    index: Int = 0,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = VelorTheme.spacing.xxs,
                    end = VelorTheme.spacing.xxs,
                    top = VelorTheme.spacing.sm,
                    bottom = VelorTheme.spacing.xs,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
            ) {
                SkeletonBox(width = numberWidth, height = VelorTheme.spacing.lg)
                SkeletonBox(width = weekdayWidths[index.mod(weekdayWidths.size)], height = VelorTheme.spacing.sm)
            }
            SkeletonBox(width = totalWidth, height = VelorTheme.spacing.sm)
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
                DayHeaderSkeleton()
                LedgerRowSkeleton(divider = false)
            }
        }
    }
}
