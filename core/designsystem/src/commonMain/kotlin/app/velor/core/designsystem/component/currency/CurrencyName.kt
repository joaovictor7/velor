package app.velor.core.designsystem.component.currency

import androidx.compose.runtime.Composable
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.currency_name_ars
import app.velor.core.designsystem.resources.currency_name_aud
import app.velor.core.designsystem.resources.currency_name_brl
import app.velor.core.designsystem.resources.currency_name_cad
import app.velor.core.designsystem.resources.currency_name_chf
import app.velor.core.designsystem.resources.currency_name_eur
import app.velor.core.designsystem.resources.currency_name_gbp
import app.velor.core.designsystem.resources.currency_name_usd
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal fun currencyNameResource(code: String): StringResource? = when (code.uppercase()) {
    "BRL" -> Res.string.currency_name_brl
    "USD" -> Res.string.currency_name_usd
    "EUR" -> Res.string.currency_name_eur
    "GBP" -> Res.string.currency_name_gbp
    "CAD" -> Res.string.currency_name_cad
    "AUD" -> Res.string.currency_name_aud
    "CHF" -> Res.string.currency_name_chf
    "ARS" -> Res.string.currency_name_ars
    else -> null
}

/** The name of the currency [code] in the language of the app; a code without a known name gives the code itself. */
@Composable
fun currencyName(code: String): String =
    currencyNameResource(code)?.let { stringResource(it) } ?: code
