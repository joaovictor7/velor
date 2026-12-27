package app.velor.core.designsystem.component.textfield

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.button.enums.IconButtonStyle
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.textfield.enums.TextFieldSize
import app.velor.core.designsystem.extension.trackTextEditing
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_arrow_forward
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource

private const val DISABLED_ALPHA = 0.4f
private val contentPadding = VelorTheme.spacing.md
private val defaultActionPadding = VelorTheme.spacing.xs

@Composable
fun TextField(
    modifier: Modifier = Modifier,
    state: TextFieldState,
    placeholderText: String? = null,
    size: TextFieldSize = TextFieldSize.Medium,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    isError: Boolean = false,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.SingleLine,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
    leading: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = VelorTheme.colors
    BasicTextField(
        state = state,
        modifier = modifier
            .textFieldFrame(enabled = enabled, size = size)
            .bringIntoViewWithKeyboard()
            .trackTextEditing(),
        enabled = enabled,
        readOnly = readOnly,
        inputTransformation = inputTransformation,
        textStyle = VelorTheme.typography.body.copy(color = colors.ink),
        keyboardOptions = keyboardOptions,
        onKeyboardAction = rememberKeyboardAction(onKeyboardAction, keyboardOptions.imeAction),
        lineLimits = lineLimits,
        cursorBrush = SolidColor(colors.accent),
        outputTransformation = outputTransformation,
        decorator = velorTextFieldDecorator(
            state = state,
            placeholderText = placeholderText,
            isError = isError,
            leading = leading,
            action = action,
        ),
    )
}

internal fun Modifier.textFieldFrame(enabled: Boolean, size: TextFieldSize): Modifier =
    alpha(if (enabled) 1f else DISABLED_ALPHA).height(size.height)

internal fun velorTextFieldDecorator(
    state: TextFieldState,
    placeholderText: String?,
    isError: Boolean,
    leading: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)?,
    actionEndPadding: Dp = defaultActionPadding,
): TextFieldDecorator = TextFieldDecorator { innerTextField ->
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    val borderColor = if (isError) colors.expense else colors.line
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface, shape)
            .border(VelorTheme.stroke.hairline, borderColor, shape)
            .clip(shape)
            .padding(start = contentPadding, end = if (action != null) actionEndPadding else contentPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (state.text.isEmpty() && placeholderText != null) {
                Text(text = placeholderText, color = colors.muted, maxLines = 1)
            }
            innerTextField()
        }
        action?.invoke()
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        val email = rememberTextFieldState()
        val name = rememberTextFieldState("nome@email.com")
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            TextField(
                modifier = Modifier.fillMaxWidth(),
                state = email,
                placeholderText = "nome@email.com",
                size = TextFieldSize.Large,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                action = {
                    IconButton(style = IconButtonStyle.Filled, onClick = { }) {
                        Icon(painter = painterResource(Res.drawable.ic_arrow_forward), contentDescription = null)
                    }
                },
            )
            TextField(modifier = Modifier.fillMaxWidth(), state = name, isError = true)
        }
    }
}
