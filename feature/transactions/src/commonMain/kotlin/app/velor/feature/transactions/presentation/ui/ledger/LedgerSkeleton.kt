package app.velor.feature.transactions.presentation.ui.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.skeleton.AmountPairSkeleton
import app.velor.core.designsystem.component.skeleton.DayHeaderSkeleton
import app.velor.core.designsystem.component.skeleton.LedgerRowSkeleton
import app.velor.core.designsystem.component.skeleton.Skeleton
import app.velor.core.designsystem.component.skeleton.SkeletonBox
import app.velor.core.designsystem.theme.VelorTheme

private val skeletonDayRows = listOf(1, 2, 1, 2)
private val skeletonChipWidths = listOf(52.dp, 100.dp, 94.dp, 82.dp)

@Composable
internal fun LedgerSkeleton() {
    Skeleton(
        loading = true,
        placeholder = {
            Column {
                Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                        skeletonChipWidths.forEach { width ->
                            SkeletonBox(width = width, height = VelorTheme.sizing.controlSm, shape = CircleShape)
                        }
                    }
                    AmountPairSkeleton()
                }
                Column(verticalArrangement = Arrangement.spacedBy(ledgerSectionSpacing)) {
                    skeletonDayRows.forEachIndexed { day, rows ->
                        Column {
                            DayHeaderSkeleton(index = day)
                            repeat(rows) { LedgerRowSkeleton(index = day * 2 + it, divider = it < rows - 1) }
                        }
                    }
                }
            }
        },
        content = {},
    )
}
