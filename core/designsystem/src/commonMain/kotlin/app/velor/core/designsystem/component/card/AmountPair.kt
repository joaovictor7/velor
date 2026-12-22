package app.velor.core.designsystem.component.card

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE

/**
 * Two labelled amounts side by side in one outlined box; [startNote] and [endNote] sit under each amount. [endSigned]
 * is for a result: the end amount shows its sign, and a gain is in the income color.
 */
@Composable
fun AmountPair(
    modifier: Modifier = Modifier,
    startLabel: String,
    startCents: Long,
    endLabel: String,
    endCents: Long,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    startNote: (@Composable () -> Unit)? = null,
    endNote: (@Composable () -> Unit)? = null,
    endSigned: Boolean = false,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .border(BorderStroke(VelorTheme.stroke.hairline, colors.line), shape),
    ) {
        PairCell(
            modifier = Modifier.weight(1f),
            label = startLabel,
            cents = startCents,
            currencyCode = currencyCode,
            note = startNote,
        )
        Column(modifier = Modifier.fillMaxHeight().width(VelorTheme.stroke.hairline).background(colors.line)) {}
        PairCell(
            modifier = Modifier.weight(1f),
            label = endLabel,
            cents = endCents,
            currencyCode = currencyCode,
            note = endNote,
            signed = endSigned,
        )
    }
}

@Composable
private fun PairCell(
    modifier: Modifier,
    label: String,
    cents: Long,
    currencyCode: String,
    note: (@Composable () -> Unit)?,
    signed: Boolean = false,
) {
    Column(
        modifier = modifier.padding(horizontal = VelorTheme.spacing.md, vertical = VelorTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
    ) {
        Text(text = label, variant = TextVariant.Kicker, maxLines = 1)
        MoneyText(
            cents = cents,
            currencyCode = currencyCode,
            type = if (signed && cents > 0) MoneyType.Income else MoneyType.Neutral,
            variant = TextVariant.Amount,
            showSign = signed,
        )
        note?.invoke()
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        AmountPair(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            startLabel = "Saldo atual",
            startCents = 1245030,
            endLabel = "Resultado do mês",
            endCents = 32050,
            startNote = { Text(text = "em 3 contas", variant = TextVariant.Caption) },
            endNote = { Text(text = "previsto R$ 120,00", variant = TextVariant.Caption) },
            endSigned = true,
        )
    }
}
