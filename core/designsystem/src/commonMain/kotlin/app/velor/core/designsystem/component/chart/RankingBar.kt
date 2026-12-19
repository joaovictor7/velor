package app.velor.core.designsystem.component.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.chart.enums.DeltaTrend
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource

private val rowVerticalPadding = VelorTheme.spacing.xs
private val sectionGap = VelorTheme.spacing.xs
private val barGap = VelorTheme.spacing.sm
private val valueMinWidth = 96.dp
private val deltaWidth = 88.dp
private val trackHeight = VelorTheme.spacing.xs
private val trackRadius = VelorTheme.radius.tiny
private val chevronSize = VelorTheme.sizing.iconSm

@Composable
fun RankingBar(
    modifier: Modifier = Modifier,
    name: String,
    valueCents: Long,
    percentLabel: String,
    fraction: Float,
    delta: String? = null,
    deltaTrend: DeltaTrend = DeltaTrend.Flat,
    deltaDescription: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = VelorTheme.colors
    val trackShape = RoundedCornerShape(trackRadius)
    val deltaColor = when (deltaTrend) {
        DeltaTrend.Up -> colors.expense
        DeltaTrend.Down -> colors.income
        DeltaTrend.Flat -> colors.muted
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = rowVerticalPadding),
        verticalArrangement = Arrangement.spacedBy(sectionGap),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            Text(
                modifier = Modifier.weight(1f).alignByBaseline(),
                text = name,
                variant = TextVariant.BodyMedium,
                maxLines = 1,
            )
            Text(
                modifier = Modifier.alignByBaseline(),
                text = percentLabel,
                variant = TextVariant.MonoCaption,
            )
            MoneyText(
                modifier = Modifier.widthIn(min = valueMinWidth).alignByBaseline(),
                cents = valueCents,
                variant = TextVariant.AmountSmall,
                textAlign = TextAlign.End,
            )
            if (onClick != null) {
                Icon(
                    modifier = Modifier.size(chevronSize),
                    painter = painterResource(Res.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = colors.muted,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(barGap),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(trackHeight)
                    .background(colors.surface2, trackShape)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceIn(0f, 1f))
                        .height(trackHeight)
                        .background(colors.primary, trackShape)
                )
            }
            if (delta != null) {
                MaterialText(
                    modifier = Modifier.width(deltaWidth).then(
                        if (deltaDescription == null) {
                            Modifier
                        } else {
                            Modifier.clearAndSetSemantics { contentDescription = deltaDescription }
                        },
                    ),
                    text = delta,
                    style = VelorTheme.typography.monoSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = deltaColor,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            RankingBar(
                name = "Pagamentos",
                valueCents = 421090,
                percentLabel = "25%",
                fraction = 1f,
                delta = "▲ 12% vs nov",
                deltaTrend = DeltaTrend.Up,
                onClick = { },
            )
            RankingBar(
                name = "Moradia",
                valueCents = 389000,
                percentLabel = "23%",
                fraction = 0.7f,
                delta = "▼ 4% vs nov",
                deltaTrend = DeltaTrend.Down,
                onClick = { },
            )
            RankingBar(name = "Carro", valueCents = 210000, percentLabel = "21%", fraction = 0.46f, delta = "novo")
        }
    }
}
