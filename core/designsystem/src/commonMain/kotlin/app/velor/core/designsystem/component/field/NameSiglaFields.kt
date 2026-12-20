package app.velor.core.designsystem.component.field

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.designsystem.component.textfield.rememberSyncedTextFieldState
import app.velor.core.designsystem.component.textfield.textLimit
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.field_error_name
import app.velor.core.designsystem.resources.field_error_sigla
import app.velor.core.designsystem.resources.field_name
import app.velor.core.designsystem.resources.field_sigla
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.FinanceLimits
import org.jetbrains.compose.resources.stringResource

private val siglaFieldWidth = VelorTheme.sizing.controlLg + VelorTheme.spacing.lg
private val nameLimit = textLimit(FinanceLimits.NAME_MAX_LENGTH)
private val siglaLimit = textLimit(FinanceLimits.SIGLA_LENGTH, upperCase = true)

/** Name and 2-letter sigla side by side, with the validation messages below. */
@Composable
fun NameSiglaFields(
    name: String,
    sigla: String,
    nameError: Boolean,
    siglaError: Boolean,
    namePlaceholder: String,
    onNameChange: (String) -> Unit,
    onSiglaChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val nameState = rememberSyncedTextFieldState(name, onNameChange)
    val siglaState = rememberSyncedTextFieldState(sigla, onSiglaChange)
    val nameMessage = if (nameError) stringResource(Res.string.field_error_name) else null
    val siglaMessage = if (siglaError) stringResource(Res.string.field_error_sigla) else null
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
        Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
            Field(
                modifier = Modifier.weight(1f),
                label = stringResource(Res.string.field_name),
                error = nameMessage,
                showError = false,
            ) { fieldModifier ->
                TextField(
                    modifier = Modifier.fillMaxWidth().then(fieldModifier),
                    state = nameState,
                    placeholderText = namePlaceholder,
                    isError = nameError,
                    inputTransformation = nameLimit,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next,
                    ),
                )
            }
            Field(
                modifier = Modifier.width(siglaFieldWidth),
                label = stringResource(Res.string.field_sigla),
                error = siglaMessage,
                showError = false,
            ) { fieldModifier ->
                TextField(
                    modifier = Modifier.fillMaxWidth().then(fieldModifier),
                    state = siglaState,
                    isError = siglaError,
                    inputTransformation = siglaLimit,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Done,
                    ),
                )
            }
        }
        nameMessage?.let { FieldError(text = it) }
        siglaMessage?.let { FieldError(text = it) }
    }
}
