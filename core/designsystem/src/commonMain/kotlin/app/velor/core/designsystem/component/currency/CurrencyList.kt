package app.velor.core.designsystem.component.currency

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import app.velor.core.designsystem.component.choice.RadioMark
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.SUPPORTED_CURRENCY_CODES

private val rowHorizontalPadding = VelorTheme.spacing.xxs
private val rowVerticalPadding = VelorTheme.spacing.xs

/**
 * Single choice among [currencies]: the symbol, the name and the code of each one, with a radio mark. The rows grow
 * with the font and do not scroll by themselves: put the list in an `AdaptiveSheet`, whose body scrolls.
 */
@Composable
fun CurrencyList(
    modifier: Modifier = Modifier,
    currencies: List<String> = SUPPORTED_CURRENCY_CODES,
    selected: String?,
    onSelect: (String) -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth().selectableGroup()) {
        currencies.forEach { code ->
            CurrencyOption(
                code = code,
                selected = selected != null && code.equals(selected, ignoreCase = true),
                onClick = { onSelect(code) },
            )
        }
    }
}

@Composable
private fun CurrencyOption(code: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(VelorTheme.radius.small)
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = VelorTheme.sizing.controlLg)
                .clip(shape)
                .pointerInteraction(shape = shape)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = rowHorizontalPadding, vertical = rowVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            CurrencyTile(code = code, minWidth = VelorTheme.sizing.controlSm)
            Text(modifier = Modifier.weight(1f), text = currencyName(code), variant = TextVariant.BodyMedium)
            Text(text = code.uppercase(), variant = TextVariant.MonoCaption, color = VelorTheme.colors.muted)
            RadioMark(selected = selected)
        }
        Divider()
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        CurrencyList(modifier = Modifier.padding(VelorTheme.spacing.md), selected = "USD", onSelect = {})
    }
}

@Composable
@Preview(name = "320dp 1.3x", widthDp = 320)
private fun NarrowLargeFontPreview() {
    VelorTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.3f)) {
            CurrencyList(
                modifier = Modifier.padding(VelorTheme.spacing.md),
                currencies = listOf("BRL", "USD", "CHF", "ARS"),
                selected = "BRL",
                onSelect = {},
            )
        }
    }
}
