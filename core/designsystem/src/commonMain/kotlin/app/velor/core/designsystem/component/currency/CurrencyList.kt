package app.velor.core.designsystem.component.currency

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import app.velor.core.designsystem.component.choice.ChoiceRow
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.SUPPORTED_CURRENCY_CODES

@Composable
fun CurrencyList(
    modifier: Modifier = Modifier,
    selected: String?,
    onSelect: (String) -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth().selectableGroup()) {
        SUPPORTED_CURRENCY_CODES.forEach { code ->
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
    ChoiceRow(
        title = currencyName(code),
        selected = selected,
        leading = { CurrencyTile(code = code, minWidth = VelorTheme.sizing.controlSm) },
        trailing = {
            Text(text = code.uppercase(), variant = TextVariant.MonoCaption, color = VelorTheme.colors.muted)
        },
        onClick = onClick,
    )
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
                selected = "BRL",
                onSelect = {},
            )
        }
    }
}
