package app.velor.core.designsystem.component.amount

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.keypad.Keypad
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.amount_entry_sign
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.AmountKey
import org.jetbrains.compose.resources.stringResource

private const val SIGN_KEY = "\u00B1"

/**
 * The numeric keypad of [AmountEntry], for screens that place it apart from the amount. It only reports the keys as
 * [AmountKey]. With [signed] the extra key flips the sign, otherwise it types "00".
 */
@Composable
fun AmountKeypad(
    modifier: Modifier = Modifier,
    signed: Boolean = true,
    onKey: (AmountKey) -> Unit,
) {
    Keypad(
        modifier = modifier,
        extraKey = if (signed) SIGN_KEY else "00",
        extraKeyDescription = if (signed) stringResource(Res.string.amount_entry_sign) else null,
        onKey = { key -> onKey(if (signed && key == SIGN_KEY) AmountKey.ToggleSign else AmountKey.Digits(key)) },
        onBackspace = { onKey(AmountKey.Backspace) },
        onBackspaceLongClick = { onKey(AmountKey.Clear) },
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        AmountKeypad(onKey = { })
    }
}
