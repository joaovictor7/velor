package app.velor.core.designsystem.component.field

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.designsystem.component.textfield.rememberSyncedTextFieldState
import app.velor.core.designsystem.component.textfield.textLimit
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.field_error_name
import app.velor.core.designsystem.resources.field_name
import app.velor.core.domain.finance.model.FinanceLimits
import org.jetbrains.compose.resources.stringResource

private val nameLimit = textLimit(FinanceLimits.NAME_MAX_LENGTH)

@Composable
fun NameField(
    name: String,
    nameError: Boolean,
    placeholder: String,
    onNameChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onKeyboardAction: KeyboardActionHandler? = null,
) {
    val state = rememberSyncedTextFieldState(name, onNameChange)
    Field(
        modifier = modifier,
        label = stringResource(Res.string.field_name),
        error = if (nameError) stringResource(Res.string.field_error_name) else null,
    ) { fieldModifier ->
        TextField(
            modifier = Modifier.fillMaxWidth().then(fieldModifier),
            state = state,
            placeholderText = placeholder,
            isError = nameError,
            inputTransformation = nameLimit,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = if (onKeyboardAction == null) ImeAction.Done else ImeAction.Go,
            ),
            onKeyboardAction = onKeyboardAction?.let { action ->
                KeyboardActionHandler { performDefaultAction ->
                    onNameChange(state.text.toString())
                    action.onKeyboardAction(performDefaultAction)
                }
            },
        )
    }
}
