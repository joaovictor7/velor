package app.velor.feature.login.presentation.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_privacy_link
import app.velor.feature.login.resources.login_terms_link
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LegalText(
    template: StringResource,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
) {
    val colors = VelorTheme.colors
    val terms = stringResource(Res.string.login_terms_link)
    val privacy = stringResource(Res.string.login_privacy_link)
    val full = stringResource(template, terms, privacy)
    val text = buildAnnotatedString {
        append(full)
        listOf(terms, privacy).forEach { link ->
            val start = full.indexOf(link)
            if (start >= 0) {
                addStyle(SpanStyle(color = colors.ink, fontWeight = FontWeight.SemiBold), start, start + link.length)
            }
        }
    }
    Text(modifier = modifier, text = text, variant = TextVariant.Caption, color = colors.muted, textAlign = textAlign)
}
