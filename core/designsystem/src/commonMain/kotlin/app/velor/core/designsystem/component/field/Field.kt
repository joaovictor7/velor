package app.velor.core.designsystem.component.field

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.designsystem.theme.VelorTheme

/**
 * A labeled form field. [content] receives a modifier that gives the input its label and [error] as semantics, so a
 * screen reader announces them with the field; apply it to the input. The error text is drawn under the field unless
 * [showError] is false, when the caller places a [FieldError] where it fits.
 */
@Composable
fun Field(
    modifier: Modifier = Modifier,
    label: String,
    error: String? = null,
    showError: Boolean = true,
    content: @Composable (fieldModifier: Modifier) -> Unit,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        Text(modifier = Modifier.clearAndSetSemantics { }, text = label, variant = TextVariant.Kicker)
        content(
            Modifier.semantics {
                contentDescription = label
                error?.let { error(it) }
            },
        )
        if (error != null && showError) FieldError(text = error)
    }
}

@Composable
fun FieldError(modifier: Modifier = Modifier, text: String) {
    Text(
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        text = text,
        variant = TextVariant.BodySmall,
        color = VelorTheme.colors.expense,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Field(label = "Nome", error = "Informe um nome") { fieldModifier ->
            TextField(modifier = fieldModifier, state = rememberTextFieldState(), isError = true)
        }
    }
}
