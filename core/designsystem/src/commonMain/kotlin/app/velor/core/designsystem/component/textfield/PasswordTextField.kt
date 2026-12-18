package app.velor.core.designsystem.component.textfield

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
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
    textValue: String,
    placeholderText: String? = null,
    size: TextFieldSize = TextFieldSize.Medium,
    enabled: Boolean = true,
    isError: Boolean = false,
    imeAction: ImeAction = ImeAction.Done,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    onTextChanged: (String) -> Unit,
) {
    var hidden by rememberSaveable { mutableStateOf(true) }
    TextField(
        modifier = modifier,
        textValue = textValue,
        placeholderText = placeholderText,
        size = size,
        enabled = enabled,
        isError = isError,
        keyboardType = KeyboardType.Password,
        imeAction = imeAction,
        keyboardActions = keyboardActions,
        visualTransformation = if (hidden) PasswordVisualTransformation() else VisualTransformation.None,
        action = {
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
                    color = VelorTheme.colors.muted,
                    maxLines = 1,
                )
            }
        },
        onTextChanged = onTextChanged,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        var password by rememberSaveable { mutableStateOf("segredo123") }
        Column(modifier = Modifier.padding(VelorTheme.spacing.semiLarge)) {
            PasswordTextField(
                modifier = Modifier.fillMaxWidth(),
                textValue = password,
                size = TextFieldSize.Large,
            ) { password = it }
        }
    }
}
