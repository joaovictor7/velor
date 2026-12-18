package app.velor.core.designsystem.component.textfield

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.textfield.enums.TextFieldSize
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.password_field_hide
import app.velor.core.designsystem.resources.password_field_show
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

private val toggleHeight = 44.dp
private val toggleHorizontalPadding = 12.dp

@Composable
fun PasswordTextField(
    modifier: Modifier = Modifier,
    state: TextFieldState,
    placeholderText: String? = null,
    size: TextFieldSize = TextFieldSize.Medium,
    enabled: Boolean = true,
    isError: Boolean = false,
    imeAction: ImeAction = ImeAction.Done,
    onKeyboardAction: KeyboardActionHandler? = null,
) {
    val colors = VelorTheme.colors
    var hidden by rememberSaveable { mutableStateOf(true) }
    val toggle: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .height(toggleHeight)
                .clip(RoundedCornerShape(VelorTheme.radius.medium))
                .clickable(enabled = enabled, role = Role.Button) { hidden = !hidden }
                .padding(horizontal = toggleHorizontalPadding),
            contentAlignment = Alignment.Center,
        ) {
            val label = if (hidden) Res.string.password_field_show else Res.string.password_field_hide
            Text(
                text = stringResource(label),
                variant = TextVariant.Label,
                color = colors.muted,
                maxLines = 1,
            )
        }
    }
    BasicSecureTextField(
        state = state,
        modifier = modifier.textFieldFrame(enabled = enabled, size = size),
        enabled = enabled,
        textStyle = VelorTheme.typography.body.copy(color = colors.ink),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (hidden) KeyboardType.Password else KeyboardType.PasswordVisible,
            autoCorrectEnabled = false,
            imeAction = imeAction,
        ),
        onKeyboardAction = onKeyboardAction,
        cursorBrush = SolidColor(colors.accent),
        decorator = velorTextFieldDecorator(
            state = state,
            placeholderText = placeholderText,
            isError = isError,
            action = toggle,
        ),
        textObfuscationMode = if (hidden) TextObfuscationMode.Hidden else TextObfuscationMode.Visible,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        val password = rememberTextFieldState("segredo123")
        Column(modifier = Modifier.padding(VelorTheme.spacing.semiLarge)) {
            PasswordTextField(
                modifier = Modifier.fillMaxWidth(),
                state = password,
                size = TextFieldSize.Large,
            )
        }
    }
}
