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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.parse_apply
import app.velor.core.designsystem.resources.parse_understood
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

private val cardStartPadding = VelorTheme.spacing.md
private val cardOtherPadding = VelorTheme.spacing.sm
private val pieceHorizontalPadding = VelorTheme.spacing.xs
private val pieceVerticalPadding = VelorTheme.spacing.xxs
private val pieceRadius = VelorTheme.radius.small
private val titleGap = VelorTheme.spacing.xxs

class ParsePiece(val text: String, val hiddenText: String = text, val hiddenLabel: String = hiddenText)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParseCard(
    modifier: Modifier = Modifier,
    pieces: List<ParsePiece>,
    notes: List<String> = emptyList(),
    title: String = stringResource(Res.string.parse_understood),
    onApply: (() -> Unit)?,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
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
            modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(titleGap),
        ) {
            Text(text = title, variant = TextVariant.Kicker)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
            ) {
                pieces.forEach { Piece(it) }
            }
            notes.forEach { Text(text = it, variant = TextVariant.BodySmall, color = colors.muted) }
        }
        if (onApply != null) Button(text = stringResource(Res.string.parse_apply), onClick = onApply)
    }
}

@Composable
private fun Piece(piece: ParsePiece) {
    val hidden = LocalPrivacy.current
    val base = Modifier
        .background(VelorTheme.colors.surface2, RoundedCornerShape(pieceRadius))
        .padding(horizontal = pieceHorizontalPadding, vertical = pieceVerticalPadding)
    MaterialText(
        modifier = if (hidden) base.clearAndSetSemantics { contentDescription = piece.hiddenLabel } else base,
        text = if (hidden) piece.hiddenText else piece.text,
        style = VelorTheme.typography.monoCaption.copy(fontWeight = FontWeight.SemiBold),
        color = VelorTheme.colors.ink,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ParseCard(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            pieces = listOf("R$ 48,90", "Mercado", "Inter", "ontem").map { ParsePiece(it) },
            onApply = { },
        )
    }
}
