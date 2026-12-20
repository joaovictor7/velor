package app.velor.core.designsystem.component.installment

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.progress.isDense
import app.velor.core.designsystem.theme.VelorTheme

/**
 * One mark per installment (up to 98) with the installments in [highlighted] (counted from 1) filled and the rest in
 * the line colour; numbers outside 1..[total] are ignored. Decorative: the caller describes it.
 */
@Composable
fun InstallmentRangeMarks(
    modifier: Modifier = Modifier,
    highlighted: Set<Int>,
    total: Int,
    color: Color = Color.Unspecified,
) {
    val colors = VelorTheme.colors
    val fill = if (color == Color.Unspecified) colors.primary else color
    val gap = if (isDense(total)) VelorTheme.stroke.regular else VelorTheme.spacing.xxs
    val shape = RoundedCornerShape(VelorTheme.radius.tiny)
    Row(
        modifier = modifier.fillMaxWidth().height(VelorTheme.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        for (position in 1..total) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(VelorTheme.spacing.sm)
                    .background(if (position in highlighted) fill else colors.line, shape),
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
        ) {
            InstallmentRangeMarks(highlighted = setOf(7), total = 12)
            InstallmentRangeMarks(highlighted = (7..12).toSet(), total = 12)
            InstallmentRangeMarks(highlighted = (20..48).toSet(), total = 48)
        }
    }
}
