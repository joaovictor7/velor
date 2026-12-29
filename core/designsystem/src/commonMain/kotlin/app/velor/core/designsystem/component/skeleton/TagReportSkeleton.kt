package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.theme.VelorTheme

private const val CATEGORY_ROWS = 4
private const val ENTRY_ROWS = 4

private val nameWidth = 220.dp
private val countWidth = 196.dp
private val categoriesTitleWidth = 148.dp
private val entriesTitleWidth = 96.dp

@Composable
fun TagReportSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            SkeletonBox(width = nameWidth, height = VelorTheme.spacing.lg)
            SkeletonBox(width = countWidth, height = VelorTheme.spacing.sm)
        }
        AmountPairSkeleton(startNote = true, endNote = true)
        Column {
            SkeletonBox(
                modifier = Modifier.padding(bottom = VelorTheme.spacing.xs),
                width = categoriesTitleWidth,
                height = VelorTheme.spacing.sm,
            )
            repeat(CATEGORY_ROWS) { RankingBarSkeleton(index = it, withIcon = true) }
        }
        Column {
            SkeletonBox(
                modifier = Modifier.padding(bottom = VelorTheme.spacing.xxs),
                width = entriesTitleWidth,
                height = VelorTheme.spacing.sm,
            )
            repeat(ENTRY_ROWS) { LedgerRowSkeleton(index = it, showPaidMark = false) }
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ShimmerProvider {
            TagReportSkeleton(modifier = Modifier.padding(VelorTheme.spacing.md))
        }
    }
}
