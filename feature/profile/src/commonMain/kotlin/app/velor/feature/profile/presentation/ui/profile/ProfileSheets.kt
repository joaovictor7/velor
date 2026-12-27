package app.velor.feature.profile.presentation.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import app.velor.core.auth.util.passwordRequirements
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonSize
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.dialog.ConfirmDialog
import app.velor.core.designsystem.component.field.Field
import app.velor.core.designsystem.component.field.FieldError
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.textfield.PasswordTextField
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.designsystem.component.textfield.rememberCapitalizedTextFieldState
import app.velor.core.designsystem.component.textfield.textLimit
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.profile.presentation.ui.profile.viewmodel.ProfileError
import app.velor.feature.profile.presentation.ui.profile.viewmodel.ProfileIntent
import app.velor.feature.profile.presentation.ui.profile.viewmodel.ProfileIntentReceiver
import app.velor.feature.profile.presentation.ui.profile.viewmodel.ProfileSheet
import app.velor.feature.profile.presentation.ui.profile.viewmodel.ProfileUiState
import app.velor.feature.profile.resources.Res
import app.velor.feature.profile.resources.profile_change_email
import app.velor.feature.profile.resources.profile_change_name
import app.velor.feature.profile.resources.profile_change_password
import app.velor.feature.profile.resources.profile_delete_account
import app.velor.feature.profile.resources.profile_delete_dialog_confirm
import app.velor.feature.profile.resources.profile_delete_dialog_title
import app.velor.feature.profile.resources.profile_delete_export
import app.velor.feature.profile.resources.profile_delete_text
import app.velor.feature.profile.resources.profile_delete_text_web
import app.velor.feature.profile.resources.profile_email_note
import app.velor.feature.profile.resources.profile_error_current_password
import app.velor.feature.profile.resources.profile_error_delete_unconfirmed
import app.velor.feature.profile.resources.profile_error_delete_unconfirmed_web
import app.velor.feature.profile.resources.profile_error_email
import app.velor.feature.profile.resources.profile_error_endpoint
import app.velor.feature.profile.resources.profile_error_name
import app.velor.feature.profile.resources.profile_error_network
import app.velor.feature.profile.resources.profile_error_password_not_set
import app.velor.feature.profile.resources.profile_error_password_unconfirmed
import app.velor.feature.profile.resources.profile_error_same_email
import app.velor.feature.profile.resources.profile_error_same_password
import app.velor.feature.profile.resources.profile_error_too_many
import app.velor.feature.profile.resources.profile_error_too_many_minutes
import app.velor.feature.profile.resources.profile_error_too_many_seconds
import app.velor.feature.profile.resources.profile_error_unavailable
import app.velor.feature.profile.resources.profile_error_unknown
import app.velor.feature.profile.resources.profile_error_weak_password
import app.velor.feature.profile.resources.profile_forgot_current_password
import app.velor.feature.profile.resources.profile_label_current_password
import app.velor.feature.profile.resources.profile_label_name
import app.velor.feature.profile.resources.profile_label_new_email
import app.velor.feature.profile.resources.profile_label_new_password
import app.velor.feature.profile.resources.profile_requirement_length
import app.velor.feature.profile.resources.profile_requirement_letter
import app.velor.feature.profile.resources.profile_requirement_number
import app.velor.feature.profile.resources.profile_reset_password
import app.velor.feature.profile.resources.profile_reset_text
import app.velor.feature.profile.resources.profile_save
import app.velor.feature.profile.resources.profile_send_link
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.stringResource
import app.velor.core.ui.resources.Res as UiRes
import app.velor.core.ui.resources.cancel

private const val NAME_MAX_LENGTH = 80
private const val SECONDS_PER_MINUTE = 60

private typealias Dispatch = (Intent<ProfileIntentReceiver>) -> Unit

@Composable
internal fun ProfileSheets(uiState: ProfileUiState, onExecuteIntent: Dispatch) {
    val dismiss = { onExecuteIntent(ProfileIntent.CloseSheet) }
    when (uiState.sheet) {
        ProfileSheet.Name -> NameSheet(uiState, onExecuteIntent, dismiss)
        ProfileSheet.Email -> EmailSheet(uiState, onExecuteIntent, dismiss)
        ProfileSheet.Password -> PasswordSheet(uiState, onExecuteIntent, dismiss)
        ProfileSheet.Reset -> ResetSheet(uiState, onExecuteIntent, dismiss)
        ProfileSheet.Delete -> DeleteSheet(uiState, onExecuteIntent, dismiss)
        null -> Unit
    }
}

@Composable
private fun NameSheet(uiState: ProfileUiState, onExecuteIntent: Dispatch, onDismiss: () -> Unit) {
    val name = rememberCapitalizedTextFieldState(uiState.displayName) { onExecuteIntent(ProfileIntent.ClearError) }
    val save = { onExecuteIntent(ProfileIntent.SaveName(name.text)) }
    SubmitAwareSheet(uiState, stringResource(Res.string.profile_change_name), onDismiss) {
        Field(
            label = stringResource(Res.string.profile_label_name),
            error = uiState.error?.message(),
            showError = false,
        ) {
            TextField(
                modifier = Modifier.fillMaxWidth().then(it),
                state = name.state,
                enabled = !uiState.submitting,
                isError = uiState.error != null,
                inputTransformation = textLimit(NAME_MAX_LENGTH),
                outputTransformation = name.outputTransformation,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                ),
                onKeyboardAction = KeyboardActionHandler { save() },
            )
        }
        ErrorText(uiState.error)
        PrimaryButton(stringResource(Res.string.profile_save), uiState.submitting, onClick = save)
    }
}

@Composable
private fun EmailSheet(uiState: ProfileUiState, onExecuteIntent: Dispatch, onDismiss: () -> Unit) {
    val email = remember { TextFieldState() }
    val password = remember { TextFieldState() }
    ClearErrorOnChange(onExecuteIntent, email, password)
    val canSubmit by remember { derivedStateOf { email.text.isNotBlank() && password.text.isNotEmpty() } }
    val submit = {
        if (canSubmit) onExecuteIntent(ProfileIntent.SubmitEmail(email.text.toString(), password.text.toString()))
    }
    SubmitAwareSheet(uiState, stringResource(Res.string.profile_change_email), onDismiss) {
        Field(label = stringResource(Res.string.profile_label_new_email)) {
            TextField(
                modifier = Modifier.fillMaxWidth().then(it),
                state = email,
                enabled = !uiState.submitting,
                isError = uiState.error.isEmailError(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            )
        }
        CurrentPasswordField(password, uiState, ImeAction.Done, submit)
        Text(
            text = stringResource(Res.string.profile_email_note),
            variant = TextVariant.BodySmall,
            color = VelorTheme.colors.muted,
        )
        ErrorText(uiState.error)
        PrimaryButton(stringResource(Res.string.profile_send_link), uiState.submitting, canSubmit, submit)
        ForgotPasswordButton(uiState, onExecuteIntent)
    }
}

@Composable
private fun PasswordSheet(uiState: ProfileUiState, onExecuteIntent: Dispatch, onDismiss: () -> Unit) {
    val current = remember { TextFieldState() }
    val new = remember { TextFieldState() }
    ClearErrorOnChange(onExecuteIntent, current, new)
    val requirements by remember { derivedStateOf { passwordRequirements(new.text.toString()) } }
    val canSubmit by remember { derivedStateOf { current.text.isNotEmpty() && requirements.allMet } }
    val submit = {
        if (canSubmit) onExecuteIntent(ProfileIntent.SubmitPassword(current.text.toString(), new.text.toString()))
    }
    SubmitAwareSheet(uiState, stringResource(Res.string.profile_change_password), onDismiss) {
        CurrentPasswordField(current, uiState, ImeAction.Next) {}
        Field(label = stringResource(Res.string.profile_label_new_password)) {
            PasswordTextField(
                modifier = Modifier.fillMaxWidth().then(it),
                state = new,
                enabled = !uiState.submitting,
                isError = uiState.error is ProfileError.WeakPassword || uiState.error is ProfileError.SamePassword,
                onKeyboardAction = KeyboardActionHandler { submit() },
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
            Requirement(stringResource(Res.string.profile_requirement_length), requirements.hasMinLength)
            Requirement(stringResource(Res.string.profile_requirement_letter), requirements.hasLetter)
            Requirement(stringResource(Res.string.profile_requirement_number), requirements.hasNumber)
        }
        ErrorText(uiState.error)
        PrimaryButton(stringResource(Res.string.profile_change_password), uiState.submitting, canSubmit, submit)
        ForgotPasswordButton(uiState, onExecuteIntent)
    }
}

@Composable
private fun ResetSheet(uiState: ProfileUiState, onExecuteIntent: Dispatch, onDismiss: () -> Unit) {
    SubmitAwareSheet(uiState, stringResource(Res.string.profile_reset_password), onDismiss) {
        Text(
            text = stringResource(Res.string.profile_reset_text),
            variant = TextVariant.Body,
            color = VelorTheme.colors.muted,
        )
        Text(text = uiState.email, variant = TextVariant.MonoCaption)
        ErrorText(uiState.error)
        PrimaryButton(stringResource(Res.string.profile_send_link), uiState.submitting) {
            onExecuteIntent(ProfileIntent.SubmitReset)
        }
    }
}

@Composable
private fun DeleteSheet(uiState: ProfileUiState, onExecuteIntent: Dispatch, onDismiss: () -> Unit) {
    val password = remember { TextFieldState() }
    ClearErrorOnChange(onExecuteIntent, password)
    val canSubmit by remember { derivedStateOf { !uiState.hasPassword || password.text.isNotEmpty() } }
    val submit = { if (canSubmit) onExecuteIntent(ProfileIntent.SubmitDelete(password.text.toString())) }
    SubmitAwareSheet(uiState, stringResource(Res.string.profile_delete_account), onDismiss) {
        Text(
            text = deleteText(uiState.dataOnDevice),
            variant = TextVariant.Body,
            color = VelorTheme.colors.muted,
        )
        Button(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(Res.string.profile_delete_export),
            variant = ButtonVariant.Ghost,
            enabled = !uiState.submitting,
            onClick = { onExecuteIntent(ProfileIntent.OpenExport) },
        )
        if (uiState.hasPassword) CurrentPasswordField(password, uiState, ImeAction.Done, submit)
        ErrorText(uiState.error, uiState.dataOnDevice)
        Button(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(Res.string.profile_delete_account),
            variant = ButtonVariant.Destructive,
            size = ButtonSize.Large,
            enabled = canSubmit,
            loading = uiState.submitting,
            onClick = submit,
        )
    }
    if (uiState.deleteConfirmVisible) {
        ConfirmDialog(
            title = stringResource(Res.string.profile_delete_dialog_title),
            text = deleteText(uiState.dataOnDevice),
            confirmLabel = stringResource(Res.string.profile_delete_dialog_confirm),
            dismissLabel = stringResource(UiRes.string.cancel),
            destructive = true,
            onConfirm = { onExecuteIntent(ProfileIntent.ConfirmDelete) },
            onDismiss = { onExecuteIntent(ProfileIntent.DismissDeleteConfirm) },
        )
    }
}

@Composable
private fun deleteText(dataOnDevice: Boolean) = stringResource(
    if (dataOnDevice) Res.string.profile_delete_text else Res.string.profile_delete_text_web,
)

@Composable
private fun SubmitAwareSheet(
    uiState: ProfileUiState,
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    AdaptiveSheet(title = title, onDismiss = onDismiss, dismissEnabled = !uiState.submitting, content = content)
}

@Composable
private fun CurrentPasswordField(state: TextFieldState, uiState: ProfileUiState, ime: ImeAction, onDone: () -> Unit) {
    Field(label = stringResource(Res.string.profile_label_current_password)) {
        PasswordTextField(
            modifier = Modifier.fillMaxWidth().then(it),
            state = state,
            enabled = !uiState.submitting,
            isError = uiState.error is ProfileError.CurrentPasswordIncorrect,
            imeAction = ime,
            onKeyboardAction = KeyboardActionHandler { onDone() },
        )
    }
}

@Composable
private fun ForgotPasswordButton(uiState: ProfileUiState, onExecuteIntent: Dispatch) {
    Button(
        modifier = Modifier.fillMaxWidth(),
        text = stringResource(Res.string.profile_forgot_current_password),
        variant = ButtonVariant.GhostMuted,
        enabled = !uiState.submitting,
        onClick = { onExecuteIntent(ProfileIntent.OpenSheet(ProfileSheet.Reset)) },
    )
}

@Composable
private fun PrimaryButton(text: String, loading: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        modifier = Modifier.fillMaxWidth(),
        text = text,
        size = ButtonSize.Large,
        enabled = enabled,
        loading = loading,
        onClick = onClick,
    )
}

@Composable
private fun Requirement(text: String, met: Boolean) {
    Text(
        text = text,
        variant = TextVariant.Caption,
        color = if (met) VelorTheme.colors.income else VelorTheme.colors.muted,
    )
}

@Composable
private fun ErrorText(error: ProfileError?, dataOnDevice: Boolean = true) {
    error?.message(dataOnDevice)?.let { FieldError(text = it) }
}

@Composable
private fun ClearErrorOnChange(onExecuteIntent: Dispatch, vararg fields: TextFieldState) {
    LaunchedEffect(fields.toList()) {
        snapshotFlow { fields.map { it.text.toString() } }
            .drop(1)
            .collect { onExecuteIntent(ProfileIntent.ClearError) }
    }
}

private fun ProfileError?.isEmailError() = this is ProfileError.InvalidEmail || this is ProfileError.SameEmail

@Composable
private fun ProfileError.message(dataOnDevice: Boolean = true): String = when (this) {
    ProfileError.InvalidName -> stringResource(Res.string.profile_error_name)
    ProfileError.InvalidEmail -> stringResource(Res.string.profile_error_email)
    ProfileError.SameEmail -> stringResource(Res.string.profile_error_same_email)
    ProfileError.WeakPassword -> stringResource(Res.string.profile_error_weak_password)
    ProfileError.SamePassword -> stringResource(Res.string.profile_error_same_password)
    ProfileError.CurrentPasswordIncorrect -> stringResource(Res.string.profile_error_current_password)
    ProfileError.PasswordNotSet -> stringResource(Res.string.profile_error_password_not_set)
    is ProfileError.TooManyRequests -> when {
        retryAfterSeconds == null -> stringResource(Res.string.profile_error_too_many)
        retryAfterSeconds >= SECONDS_PER_MINUTE -> stringResource(
            Res.string.profile_error_too_many_minutes,
            (retryAfterSeconds + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE,
        )
        else -> stringResource(Res.string.profile_error_too_many_seconds, retryAfterSeconds)
    }
    ProfileError.Network -> stringResource(Res.string.profile_error_network)
    ProfileError.EndpointNotConfigured -> stringResource(Res.string.profile_error_endpoint)
    ProfileError.Unavailable -> stringResource(Res.string.profile_error_unavailable)
    ProfileError.PasswordChangeUnconfirmed -> stringResource(Res.string.profile_error_password_unconfirmed)
    ProfileError.DeleteUnconfirmed -> stringResource(
        if (dataOnDevice) {
            Res.string.profile_error_delete_unconfirmed
        } else {
            Res.string.profile_error_delete_unconfirmed_web
        },
    )
    ProfileError.Unknown -> stringResource(Res.string.profile_error_unknown)
}
