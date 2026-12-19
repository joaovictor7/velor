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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text as MaterialText
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_flow_expense
import app.velor.core.designsystem.resources.ic_tag
import app.velor.core.designsystem.resources.parse_apply
import app.velor.core.designsystem.resources.parse_understood
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val cardStartPadding = VelorTheme.spacing.md
private val cardOtherPadding = VelorTheme.spacing.sm
private val pieceHorizontalPadding = VelorTheme.spacing.xs
private val pieceVerticalPadding = VelorTheme.spacing.xxs
private val pieceRadius = VelorTheme.radius.small
private val titleGap = VelorTheme.spacing.xxs

class ParsePiece(
    val text: String,
    val hiddenText: String = text,
    val hiddenLabel: String = hiddenText,
    val icon: DrawableResource? = null,
    val color: Color = Color.Unspecified,
    val leadingContent: (@Composable () -> Unit)? = null,
)

/**
 * Pieces the text parser understood, with an optional apply button. Without a [title], [description] is read before
 * the pieces (and [hiddenDescription] instead while values are hidden, so it must not carry amounts); the pieces and
 * the button stay reachable.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParseCard(
    modifier: Modifier = Modifier,
    pieces: List<ParsePiece>,
    notes: List<String> = emptyList(),
    title: String? = stringResource(Res.string.parse_understood),
    description: String? = null,
    hiddenDescription: String? = description,
    onApply: (() -> Unit)?,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    val spoken = if (title == null) (if (LocalPrivacy.current) hiddenDescription else description) else null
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
            modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {
                if (spoken != null) contentDescription = spoken
            },
            verticalArrangement = Arrangement.spacedBy(titleGap),
        ) {
            if (title != null) Text(text = title, variant = TextVariant.Kicker)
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
    val ink = VelorTheme.colors.ink
    val iconColor = if (piece.color == Color.Unspecified) ink else piece.color
    Row(
        modifier = if (hidden) base.clearAndSetSemantics { contentDescription = piece.hiddenLabel } else base,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
    ) {
        if (piece.leadingContent != null) {
            piece.leadingContent.invoke()
        } else if (piece.icon != null) {
            Icon(
                modifier = Modifier.size(VelorTheme.sizing.iconSm),
                painter = painterResource(piece.icon),
                contentDescription = null,
                tint = iconColor,
            )
        }
        MaterialText(
            text = if (hidden) piece.hiddenText else piece.text,
            style = VelorTheme.typography.monoCaption.copy(fontWeight = FontWeight.SemiBold),
            color = ink,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column {
            ParseCard(
                modifier = Modifier.padding(VelorTheme.spacing.md),
                pieces = listOf(
                    ParsePiece("R$ 48,90", icon = Res.drawable.ic_flow_expense, color = VelorTheme.colors.flowExpense),
                    ParsePiece("Mercado", icon = Res.drawable.ic_tag),
                    ParsePiece("Inter"),
                    ParsePiece("ontem"),
                ),
                onApply = { },
            )
            ParseCard(
                modifier = Modifier.padding(VelorTheme.spacing.md),
                pieces = listOf(ParsePiece("R$ 48,90"), ParsePiece("Mercado")),
                title = null,
                description = "Saída de R$ 48,90 em Mercado",
                hiddenDescription = "Saída em Mercado",
                onApply = null,
            )
        }
    }
}
