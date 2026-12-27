package app.velor.core.designsystem.component.textfield

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.textfield.enums.TextFieldSize
import app.velor.core.designsystem.extension.trackTextEditing
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_visibility
import app.velor.core.designsystem.resources.ic_visibility_off
import app.velor.core.designsystem.resources.password_field_hide
import app.velor.core.designsystem.resources.password_field_show
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val toggleInset = VelorTheme.spacing.xxs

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
    val shape = RoundedCornerShape(VelorTheme.radius.large - toggleInset)
    val toggle: @Composable () -> Unit = {
        val label = stringResource(if (hidden) Res.string.password_field_show else Res.string.password_field_hide)
        Box(
            modifier = Modifier
                .size(size.height - toggleInset * 2)
                .clip(shape)
                .clickable(enabled = enabled, role = Role.Button) { hidden = !hidden }
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                modifier = Modifier.size(VelorTheme.sizing.iconMd),
                painter = painterResource(if (hidden) Res.drawable.ic_visibility else Res.drawable.ic_visibility_off),
                contentDescription = null,
                tint = colors.muted,
            )
        }
    }
    BasicSecureTextField(
        state = state,
        modifier = modifier.textFieldFrame(enabled = enabled, size = size).trackTextEditing(),
        enabled = enabled,
        textStyle = VelorTheme.typography.body.copy(color = colors.ink),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (hidden) KeyboardType.Password else KeyboardType.PasswordVisible,
            autoCorrectEnabled = false,
            imeAction = imeAction,
        ),
        onKeyboardAction = rememberKeyboardAction(onKeyboardAction, imeAction),
        cursorBrush = SolidColor(colors.accent),
        decorator = velorTextFieldDecorator(
            state = state,
            placeholderText = placeholderText,
            isError = isError,
            action = toggle,
            actionEndPadding = toggleInset,
        ),
        textObfuscationMode = if (hidden) TextObfuscationMode.Hidden else TextObfuscationMode.Visible,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        val password = rememberTextFieldState("segredo123")
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            PasswordTextField(
                modifier = Modifier.fillMaxWidth(),
                state = password,
                size = TextFieldSize.Large,
            )
        }
    }
}
