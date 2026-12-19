package app.velor.core.designsystem.component.amount

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.keypad.Keypad
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.amount_entry_sign
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.AmountKey
import org.jetbrains.compose.resources.stringResource

private const val SIGN_KEY = "\u00B1"

/**
 * Money typed on the numeric keypad. It only reports the keys as [AmountKey]; the owner applies them with
 * [AmountInput.press] on its current state, so quick taps never overwrite each other. With [signed] the extra key
 * flips the sign, otherwise it types "00". With [flow] the display takes the type's colour and sign (see
 * [AmountDisplay]), which is meant for [signed] false. While the values are hidden, a [AmountInput.prefilled] value
 * is masked, also for screen readers, and only what the person types shows.
 */
@Composable
fun AmountEntry(
    modifier: Modifier = Modifier,
    amount: AmountInput,
    signed: Boolean = true,
    flow: FlowType? = null,
    onKey: (AmountKey) -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
        AmountDisplay(amount = amount, flow = flow)
        Keypad(
            extraKey = if (signed) SIGN_KEY else "00",
            extraKeyDescription = if (signed) stringResource(Res.string.amount_entry_sign) else null,
            onKey = { key -> onKey(if (signed && key == SIGN_KEY) AmountKey.ToggleSign else AmountKey.Digits(key)) },
            onBackspace = { onKey(AmountKey.Backspace) },
            onBackspaceLongClick = { onKey(AmountKey.Clear) },
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        AmountEntry(amount = AmountInput(magnitudeCents = 123450, negative = true), onKey = { })
    }
}
