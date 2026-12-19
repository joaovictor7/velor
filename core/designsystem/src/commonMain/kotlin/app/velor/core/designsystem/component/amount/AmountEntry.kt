package app.velor.core.designsystem.component.amount

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.keypad.Keypad
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.appendAmountDigits
import app.velor.core.designsystem.util.formatAmountInput
import app.velor.core.designsystem.util.removeLastAmountDigit

private const val SIGN_KEY = "\u00B1"

/**
 * Money typed on the numeric keypad: digits fill the cents from the right and the sign key flips between positive
 * and negative. [onChange] receives the magnitude in cents and whether the amount is negative.
 */
@Composable
fun AmountEntry(
    modifier: Modifier = Modifier,
    magnitudeCents: Long,
    negative: Boolean,
    onChange: (magnitudeCents: Long, negative: Boolean) -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
        Text(
            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            text = formatAmountInput(magnitudeCents, negative),
            variant = TextVariant.AmountLarge,
            textAlign = TextAlign.Center,
        )
        Keypad(
            extraKey = SIGN_KEY,
            onKey = { key ->
                if (key == SIGN_KEY) {
                    onChange(magnitudeCents, !negative)
                } else {
                    onChange(appendAmountDigits(magnitudeCents, key), negative)
                }
            },
            onBackspace = { onChange(removeLastAmountDigit(magnitudeCents), negative) },
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        AmountEntry(magnitudeCents = 123450, negative = true, onChange = { _, _ -> })
    }
}
