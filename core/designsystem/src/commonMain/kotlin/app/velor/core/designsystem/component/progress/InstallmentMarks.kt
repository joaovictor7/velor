package app.velor.core.designsystem.component.progress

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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.installment_marks_description
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

/** One mark per installment, [current] of them filled; above 24 installments the gap shrinks. */
@Composable
fun InstallmentMarks(
    modifier: Modifier = Modifier,
    current: Int,
    total: Int,
    color: Color = Color.Unspecified,
) {
    val colors = VelorTheme.colors
    val filled = filledMarks(current, total)
    val fill = if (color == Color.Unspecified) colors.primary else color
    val gap = if (isDense(total)) VelorTheme.stroke.regular else VelorTheme.spacing.xxs
    val description = stringResource(Res.string.installment_marks_description, filled, total)
    Row(
        modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        repeat(total.coerceAtLeast(0)) { index ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(VelorTheme.spacing.xxs)
                    .background(if (index < filled) fill else colors.line, RoundedCornerShape(VelorTheme.radius.full)),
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
            InstallmentMarks(current = 4, total = 10)
            InstallmentMarks(current = 18, total = 36)
        }
    }
}
