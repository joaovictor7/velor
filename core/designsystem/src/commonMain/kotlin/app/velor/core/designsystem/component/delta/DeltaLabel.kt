package app.velor.core.designsystem.component.delta

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.chart.enums.DeltaTrend
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.delta_description
import app.velor.core.designsystem.resources.delta_hidden
import app.velor.core.designsystem.resources.delta_trend_down
import app.velor.core.designsystem.resources.delta_trend_flat
import app.velor.core.designsystem.resources.delta_trend_up
import app.velor.core.designsystem.resources.ic_triangle_down
import app.velor.core.designsystem.resources.ic_triangle_up
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.HIDDEN_AMOUNT
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val triangleSize = VelorTheme.sizing.iconSm
private const val MAX_LINES = 2

/**
 * Triangle and text for a change. By default a rise is orange and a fall green, as for spending; with
 * [positiveWhenUp] (balances) it is the opposite. [sensitive] hides [text] while values are hidden: no triangle, muted
 * colour, and a spoken description that does not say whether it rose or fell, even when [description] is given.
 * The text wraps to a second line when the space is short instead of being cut.
 * [coloredText] false keeps the text in ink for use over surface2, leaving the colour to the triangle.
 */
@Composable
fun DeltaLabel(
    modifier: Modifier = Modifier,
    text: String,
    trend: DeltaTrend,
    description: String? = null,
    positiveWhenUp: Boolean = false,
    sensitive: Boolean = false,
    coloredText: Boolean = true,
) {
    val colors = VelorTheme.colors
    val masked = sensitive && LocalPrivacy.current
    val color = when {
        masked -> colors.muted
        trend == DeltaTrend.Up -> if (positiveWhenUp) colors.flowIncome else colors.flowExpense
        trend == DeltaTrend.Down -> if (positiveWhenUp) colors.flowExpense else colors.flowIncome
        else -> colors.muted
    }
    val trendWord = stringResource(
        when (trend) {
            DeltaTrend.Up -> Res.string.delta_trend_up
            DeltaTrend.Down -> Res.string.delta_trend_down
            DeltaTrend.Flat -> Res.string.delta_trend_flat
        },
    )
    val spoken = when {
        masked -> stringResource(Res.string.delta_hidden)
        description != null -> description
        else -> stringResource(Res.string.delta_description, text, trendWord)
    }
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
    ) {
        if (trend != DeltaTrend.Flat && !masked) {
            Icon(
                modifier = Modifier.size(triangleSize),
                painter = painterResource(
                    if (trend == DeltaTrend.Up) Res.drawable.ic_triangle_up else Res.drawable.ic_triangle_down,
                ),
                contentDescription = null,
                tint = color,
            )
        }
        Text(
            text = if (masked) HIDDEN_AMOUNT else text,
            variant = TextVariant.MonoSmall,
            color = if (coloredText) color else colors.ink,
            maxLines = MAX_LINES,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            DeltaLabel(text = "12%", trend = DeltaTrend.Up)
            DeltaLabel(text = "8%", trend = DeltaTrend.Down)
            DeltaLabel(text = "R$ 320,00", trend = DeltaTrend.Up, positiveWhenUp = true, sensitive = true)
            DeltaLabel(text = "igual", trend = DeltaTrend.Flat)
        }
    }
}

@Composable
@PreviewLightDark
private fun HiddenPreview() {
    VelorTheme {
        CompositionLocalProvider(LocalPrivacy provides true) {
            Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                DeltaLabel(text = "R$ 320,00", trend = DeltaTrend.Up, positiveWhenUp = true, sensitive = true)
                DeltaLabel(text = "R$ 80,00", trend = DeltaTrend.Down, description = "caiu", sensitive = true)
                DeltaLabel(text = "12%", trend = DeltaTrend.Up)
            }
        }
    }
}
