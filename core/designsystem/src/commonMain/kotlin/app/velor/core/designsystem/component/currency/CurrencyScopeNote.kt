package app.velor.core.designsystem.component.currency

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.currency_scope_note
import app.velor.core.designsystem.resources.ic_account_international
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.currencySymbol
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** "Only accounts in R$": says that a screen counts the accounts of [currencyCode] only. */
@Composable
fun CurrencyScopeNote(modifier: Modifier = Modifier, currencyCode: String) {
    val colors = VelorTheme.colors
    val text = stringResource(Res.string.currency_scope_note, currencySymbol(currencyCode))
    Row(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = text },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        Icon(
            modifier = Modifier.size(VelorTheme.sizing.iconSm).clearAndSetSemantics { },
            painter = painterResource(Res.drawable.ic_account_international),
            contentDescription = null,
            tint = colors.muted,
        )
        Text(text = text, variant = TextVariant.BodySmall, color = colors.muted)
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        CurrencyScopeNote(modifier = Modifier.padding(VelorTheme.spacing.md), currencyCode = "BRL")
    }
}
