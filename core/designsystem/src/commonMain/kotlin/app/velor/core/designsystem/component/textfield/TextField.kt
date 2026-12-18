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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.button.enums.IconButtonStyle
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.textfield.enums.TextFieldSize
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_arrow_forward
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource

private const val DISABLED_ALPHA = 0.4f
private val contentPadding = 14.dp
private val actionPadding = 6.dp

@Composable
fun TextField(
    modifier: Modifier = Modifier,
    textValue: String,
    placeholderText: String? = null,
    size: TextFieldSize = TextFieldSize.Medium,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    isError: Boolean = false,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    action: (@Composable () -> Unit)? = null,
    onTextChanged: (String) -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    val borderColor = if (isError) colors.expense else colors.line
    BasicTextField(
        value = textValue,
        onValueChange = onTextChanged,
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .height(size.height),
        enabled = enabled,
        readOnly = readOnly,
        singleLine = singleLine,
        textStyle = VelorTheme.typography.body.copy(color = colors.ink),
        cursorBrush = SolidColor(colors.accent),
        visualTransformation = visualTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = keyboardActions,
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.surface, shape)
                    .border(VelorTheme.stroke.hairline, borderColor, shape)
                    .clip(shape)
                    .padding(start = contentPadding, end = if (action != null) actionPadding else contentPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (textValue.isEmpty() && placeholderText != null) {
                        Text(text = placeholderText, color = colors.muted, maxLines = 1)
                    }
                    innerTextField()
                }
                action?.invoke()
            }
        },
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        var email by rememberSaveable { mutableStateOf("") }
        var name by rememberSaveable { mutableStateOf("nome@email.com") }
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.semiLarge),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small),
        ) {
            TextField(
                modifier = Modifier.fillMaxWidth(),
                textValue = email,
                placeholderText = "nome@email.com",
                size = TextFieldSize.Large,
                keyboardType = KeyboardType.Email,
                action = {
                    IconButton(style = IconButtonStyle.Filled, onClick = { }) {
                        Icon(painter = painterResource(Res.drawable.ic_arrow_forward), contentDescription = null)
                    }
                },
            ) { email = it }
            TextField(modifier = Modifier.fillMaxWidth(), textValue = name, isError = true) { name = it }
        }
    }
}
