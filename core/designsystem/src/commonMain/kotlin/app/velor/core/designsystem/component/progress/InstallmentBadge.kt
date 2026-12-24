package app.velor.core.designsystem.component.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.installment_marks_description
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

private val horizontalPadding = VelorTheme.spacing.xxs

/** The "4/10" label for a row of a series paid in installments, spoken as the installment out of the total. */
@Composable
fun InstallmentBadge(
    modifier: Modifier = Modifier,
    current: Int,
    total: Int,
) {
    val filled = filledMarks(current, total)
    val description = stringResource(Res.string.installment_marks_description, filled, total)
    MaterialText(
        modifier = modifier
            .clearAndSetSemantics { contentDescription = description }
            .background(VelorTheme.colors.surface2, RoundedCornerShape(VelorTheme.radius.tiny))
            .padding(horizontal = horizontalPadding),
        text = "$filled/$total",
        style = VelorTheme.typography.monoCaption.copy(fontWeight = FontWeight.SemiBold),
        color = VelorTheme.colors.ink,
        maxLines = 1,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        InstallmentBadge(current = 4, total = 10)
    }
}
