package app.velor.core.designsystem.component.field

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.designsystem.component.textfield.rememberCapitalizedTextFieldState
import app.velor.core.designsystem.component.textfield.rememberUpperCaseTextFieldState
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
private val nameInput = textLimit(FinanceLimits.NAME_MAX_LENGTH)
private val siglaLimit = textLimit(FinanceLimits.SIGLA_LENGTH)

/**
 * The mark of the account, its name and its 2-letter sigla side by side, with the validation messages below. With a
 * [logoUrl] the mark is the logo and the sigla is hidden, until it has an error to fix.
 */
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
    logoUrl: String? = null,
) {
    val nameField = rememberCapitalizedTextFieldState(name, onNameChange)
    val siglaField = rememberUpperCaseTextFieldState(sigla, onSiglaChange)
    var siglaRequested by remember(logoUrl) { mutableStateOf(logoUrl == null) }
    LaunchedEffect(siglaError) { if (siglaError) siglaRequested = true }
    val nameMessage = if (nameError) stringResource(Res.string.field_error_name) else null
    val siglaMessage = if (siglaError) stringResource(Res.string.field_error_sigla) else null
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            Sigla(
                modifier = Modifier.clearAndSetSemantics { },
                text = sigla,
                size = SiglaSize.Medium,
                imageUrl = logoUrl,
            )
            Field(
                modifier = Modifier.weight(1f),
                label = stringResource(Res.string.field_name),
                error = nameMessage,
                showError = false,
            ) { fieldModifier ->
                TextField(
                    modifier = Modifier.fillMaxWidth().then(fieldModifier),
                    state = nameField.state,
                    outputTransformation = nameField.outputTransformation,
                    placeholderText = namePlaceholder,
                    isError = nameError,
                    inputTransformation = nameInput,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next,
                    ),
                )
            }
            if (siglaRequested || siglaError) {
                Field(
                    modifier = Modifier.width(siglaFieldWidth),
                    label = stringResource(Res.string.field_sigla),
                    error = siglaMessage,
                    showError = false,
                ) { fieldModifier ->
                    TextField(
                        modifier = Modifier.fillMaxWidth().then(fieldModifier),
                        state = siglaField.state,
                        outputTransformation = siglaField.outputTransformation,
                        isError = siglaError,
                        inputTransformation = siglaLimit,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Done,
                        ),
                    )
                }
            }
        }
        nameMessage?.let { FieldError(text = it) }
        siglaMessage?.let { FieldError(text = it) }
    }
}
