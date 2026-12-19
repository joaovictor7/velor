package app.velor.core.designsystem.component.delta

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import app.velor.core.designsystem.component.chart.enums.DeltaTrend
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme

private const val VALUE = "value"
private const val DELTA = "delta"

/**
 * A large [value] with its [delta] beside it, bottom aligned. When both do not fit in the width, [delta] goes to its
 * own line under [value] instead of being cut or shrinking the value.
 */
@Composable
fun ValueWithDelta(
    modifier: Modifier = Modifier,
    value: @Composable () -> Unit,
    delta: @Composable () -> Unit,
) {
    val gap = VelorTheme.spacing.xs
    Layout(
        modifier = modifier,
        content = {
            Box(Modifier.layoutId(VALUE)) { value() }
            Box(Modifier.layoutId(DELTA)) { delta() }
        },
    ) { measurables, constraints ->
        val valueM = measurables.first { it.layoutId == VALUE }
        val deltaM = measurables.first { it.layoutId == DELTA }
        val space = gap.roundToPx()
        val width = constraints.maxWidth
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val deltaP = deltaM.measure(loose)
        val inline = valueM.maxIntrinsicWidth(Constraints.Infinity) + space + deltaP.width <= width
        val valueP = valueM.measure(loose.copy(maxWidth = if (inline) width - space - deltaP.width else width))
        val layoutWidth = if (inline) valueP.width + space + deltaP.width else maxOf(valueP.width, deltaP.width)
        val layoutHeight = if (inline) maxOf(valueP.height, deltaP.height) else valueP.height + deltaP.height
        layout(layoutWidth.coerceIn(constraints.minWidth, constraints.maxWidth), layoutHeight) {
            valueP.placeRelative(0, 0)
            if (inline) {
                deltaP.placeRelative(valueP.width + space, layoutHeight - deltaP.height)
            } else {
                deltaP.placeRelative(0, valueP.height)
            }
        }
    }
}

@Composable
@Preview(name = "320dp 1.3x", widthDp = 320)
private fun NarrowLargeFontPreview() {
    VelorTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.3f)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(VelorTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
            ) {
                ValueWithDelta(
                    value = { MoneyText(cents = 1245030, variant = TextVariant.AmountLarge) },
                    delta = { DeltaLabel(text = "12% vs nov", trend = DeltaTrend.Up) },
                )
                ValueWithDelta(
                    value = { MoneyText(cents = 3200, variant = TextVariant.AmountLarge) },
                    delta = { DeltaLabel(text = "8%", trend = DeltaTrend.Down) },
                )
            }
        }
    }
}
