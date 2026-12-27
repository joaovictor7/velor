package app.velor.core.designsystem.component.field

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.LiveRegionMode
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
 * A labeled form field. The label stays readable on its own, so a screen reader announces it and then the typed
 * text. [content] receives a modifier that gives the input [error] as semantics; apply it to the input. The error text
 * is drawn under the field unless [showError] is false, when the caller places a [FieldError] where it fits; if it
 * comes up while the field has the focus, it scrolls into view, out from behind the keyboard. With [showLabel] false
 * the label is not drawn and names the input for the screen reader through that same modifier.
 */
@Composable
fun Field(
    modifier: Modifier = Modifier,
    label: String,
    showLabel: Boolean = true,
    error: String? = null,
    showError: Boolean = true,
    content: @Composable (fieldModifier: Modifier) -> Unit,
) {
    val errorRequester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(error) {
        if (error != null && showError && focused) {
            // The error is measured only in the next frame.
            withFrameNanos { }
            errorRequester.bringIntoView()
        }
    }
    Column(
        modifier = modifier.onFocusChanged { focused = it.hasFocus },
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        if (showLabel) Text(text = label, variant = TextVariant.Kicker, maxLines = 1, shrinkToFit = true)
        content(
            Modifier.semantics {
                if (!showLabel) contentDescription = label
                error?.let { error(it) }
            },
        )
        if (error != null && showError) {
            FieldError(modifier = Modifier.bringIntoViewRequester(errorRequester), text = error)
        }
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
