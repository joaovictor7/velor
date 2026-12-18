package app.velor.core.designsystem.component.textfield

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.kbd.Kbd
import app.velor.core.designsystem.component.textfield.enums.TextFieldSize
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_search
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource

private val searchIconSize = 18.dp
private val searchIconGap = 10.dp

@Composable
fun SearchField(
    modifier: Modifier = Modifier,
    state: TextFieldState,
    placeholderText: String? = null,
    shortcutHint: String? = null,
    enabled: Boolean = true,
    onKeyboardAction: KeyboardActionHandler? = null,
) {
    TextField(
        modifier = modifier,
        state = state,
        placeholderText = placeholderText,
        size = TextFieldSize.Small,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = onKeyboardAction,
        leading = {
            Icon(
                modifier = Modifier.padding(end = searchIconGap).size(searchIconSize),
                painter = painterResource(Res.drawable.ic_search),
                contentDescription = null,
                tint = VelorTheme.colors.muted,
            )
        },
        action = if (shortcutHint != null) {
            { Kbd(text = shortcutHint) }
        } else {
            null
        },
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.semiLarge)) {
            SearchField(
                modifier = Modifier.fillMaxWidth(),
                state = rememberTextFieldState(),
                placeholderText = "Buscar lançamentos",
                shortcutHint = "/",
            )
        }
    }
}
