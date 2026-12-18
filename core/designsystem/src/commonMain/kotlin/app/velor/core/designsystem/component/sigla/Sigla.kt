package app.velor.core.designsystem.component.sigla

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.theme.VelorTheme

private const val LETTERS = 2

@Composable
fun Sigla(
    modifier: Modifier = Modifier,
    text: String,
    size: SiglaSize = SiglaSize.Regular,
) {
    val colors = VelorTheme.colors
    Box(
        modifier = modifier
            .size(size.size)
            .background(colors.surface2, RoundedCornerShape(size.radius)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text.take(LETTERS).uppercase(),
            style = VelorTheme.typography.amount.copy(
                fontSize = size.fontSize,
                fontWeight = FontWeight.SemiBold,
            ),
            color = colors.ink,
            maxLines = 1,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Row(modifier = Modifier.padding(VelorTheme.spacing.semiLarge)) {
            SiglaSize.entries.forEach {
                Sigla(modifier = Modifier.padding(end = VelorTheme.spacing.small), text = "nu", size = it)
            }
        }
    }
}
