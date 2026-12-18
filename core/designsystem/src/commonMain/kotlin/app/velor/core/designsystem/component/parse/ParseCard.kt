package app.velor.core.designsystem.component.parse

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.parse_apply
import app.velor.core.designsystem.resources.parse_understood
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

private val cardStartPadding = 14.dp
private val cardOtherPadding = 10.dp
private val pieceHorizontalPadding = 7.dp
private val pieceVerticalPadding = 3.dp
private val pieceRadius = 6.dp
private val titleGap = 5.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParseCard(
    modifier: Modifier = Modifier,
    pieces: List<String>,
    onApply: () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.extraLarge)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface, shape)
            .border(VelorTheme.stroke.hairline, colors.line, shape)
            .padding(start = cardStartPadding, top = cardOtherPadding, end = cardOtherPadding)
            .padding(bottom = cardOtherPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(cardOtherPadding),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(titleGap),
        ) {
            Text(text = stringResource(Res.string.parse_understood), variant = TextVariant.Kicker)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.tiny),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.tiny),
            ) {
                pieces.forEach { Piece(it) }
            }
        }
        Button(text = stringResource(Res.string.parse_apply), onClick = onApply)
    }
}

@Composable
private fun Piece(text: String) {
    MaterialText(
        modifier = Modifier
            .background(VelorTheme.colors.surface2, RoundedCornerShape(pieceRadius))
            .padding(horizontal = pieceHorizontalPadding, vertical = pieceVerticalPadding),
        text = text,
        style = VelorTheme.typography.monoCaption.copy(fontWeight = FontWeight.SemiBold),
        color = VelorTheme.colors.ink,
        maxLines = 1,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ParseCard(
            modifier = Modifier.padding(VelorTheme.spacing.semiLarge),
            pieces = listOf("R$ 48,90", "Mercado", "Inter", "ontem"),
            onApply = { },
        )
    }
}
