package app.velor.core.designsystem.component.progress

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.installment_marks_description
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

/** The "4/10" count for a row of a series paid in installments, spoken as the installment out of the total. */
@Composable
fun InstallmentBadge(
    modifier: Modifier = Modifier,
    current: Int,
    total: Int,
) {
    val filled = filledMarks(current, total)
    val description = stringResource(Res.string.installment_marks_description, filled, total)
    Text(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        text = "$filled/$total",
        variant = TextVariant.MonoSmall,
        color = VelorTheme.colors.muted,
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
