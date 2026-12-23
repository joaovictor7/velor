package app.velor.feature.login.presentation.ui.signin

import app.velor.core.designsystem.component.field.FieldError
import app.velor.core.designsystem.component.field.Field
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonSize
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.textfield.PasswordTextField
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.domain.util.isValidEmail
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.login.presentation.ui.component.LoginLayout
import app.velor.feature.login.presentation.ui.lastaccess.LastAccessState
import app.velor.feature.login.presentation.ui.signin.viewmodel.SignInError
import app.velor.feature.login.presentation.ui.signin.viewmodel.SignInIntent
import app.velor.feature.login.presentation.ui.signin.viewmodel.SignInNotice
import app.velor.feature.login.resources.login_notice_account_gone
import app.velor.feature.login.resources.login_notice_email_pending
import app.velor.feature.login.resources.login_notice_password_changed
import app.velor.feature.login.resources.login_notice_password_maybe_changed
import app.velor.feature.login.presentation.ui.signin.viewmodel.SignInIntentReceiver
import app.velor.feature.login.presentation.ui.signin.viewmodel.SignInUiState
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_email_label
import app.velor.feature.login.resources.login_error_endpoint_not_configured
import app.velor.feature.login.resources.login_error_invalid_credentials
import app.velor.feature.login.resources.login_error_network
import app.velor.feature.login.resources.login_error_service_unavailable
import app.velor.feature.login.resources.login_error_too_many_requests
import app.velor.feature.login.resources.login_error_too_many_requests_seconds
import app.velor.feature.login.resources.login_error_unknown
import app.velor.feature.login.resources.login_forgot_password
import app.velor.feature.login.resources.login_password_label
import app.velor.feature.login.resources.login_sign_in_button
import app.velor.feature.login.resources.login_sign_in_title
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.stringResource
import androidx.compose.runtime.snapshotFlow

@Composable
internal fun SignInScreen(
    uiState: SignInUiState,
    onExecuteIntent: (Intent<SignInIntentReceiver>) -> Unit = {},
    onBack: () -> Unit = {},
    lastAccess: LastAccessState = LastAccessState.Sample,
) {
    val email = rememberTextFieldState()
    val password = remember { TextFieldState() }
    val canSubmit by remember {
        derivedStateOf { email.text.toString().isValidEmail() && password.text.isNotEmpty() }
    }
    val submit = {
        if (canSubmit && !uiState.isBusy) {
            onExecuteIntent(SignInIntent.SignIn(email.text.toString(), password.text.toString()))
        }
    }

    LaunchedEffect(email, password) {
        snapshotFlow { email.text.toString() to password.text.toString() }
            .drop(1)
            .collect { onExecuteIntent(SignInIntent.ClearError) }
    }

    LoginLayout(
        title = stringResource(Res.string.login_sign_in_title),
        lastAccess = lastAccess,
        onBack = onBack,
    ) {
        uiState.notice?.let { notice ->
            Text(
                text = stringResource(
                    when (notice) {
                        SignInNotice.PasswordChanged -> Res.string.login_notice_password_changed
                        SignInNotice.PasswordMaybeChanged -> Res.string.login_notice_password_maybe_changed
                        SignInNotice.EmailChangePending -> Res.string.login_notice_email_pending
                        SignInNotice.AccountGone -> Res.string.login_notice_account_gone
                    },
                ),
                variant = TextVariant.BodySmall,
                color = VelorTheme.colors.muted,
            )
        }
        val errorText = uiState.error?.message()
        val hasError = errorText != null
        Field(
            label = stringResource(Res.string.login_email_label),
            error = errorText,
            showError = false,
        ) { fieldModifier ->
            TextField(
                modifier = Modifier.fillMaxWidth().then(fieldModifier),
                state = email,
                enabled = !uiState.isBusy,
                isError = hasError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            )
        }
        Field(
            label = stringResource(Res.string.login_password_label),
            error = errorText,
            showError = false,
        ) { fieldModifier ->
            PasswordTextField(
                modifier = Modifier.fillMaxWidth().then(fieldModifier),
                state = password,
                enabled = !uiState.isBusy,
                isError = hasError,
                onKeyboardAction = KeyboardActionHandler { submit() },
            )
        }
        errorText?.let { FieldError(text = it) }
        Button(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(Res.string.login_sign_in_button),
            size = ButtonSize.Large,
            enabled = canSubmit && !uiState.isSendingReset,
            loading = uiState.isLoading,
            onClick = { submit() },
        )
        val forgotPasswordText = stringResource(Res.string.login_forgot_password)
        Button(
            modifier = Modifier.fillMaxWidth().semantics {
                if (uiState.isSendingReset) {
                    contentDescription = forgotPasswordText
                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                    liveRegion = LiveRegionMode.Polite
                }
            },
            text = forgotPasswordText,
            variant = ButtonVariant.GhostMuted,
            enabled = !uiState.isLoading,
            loading = uiState.isSendingReset,
            onClick = { onExecuteIntent(SignInIntent.ForgotPassword(email.text.toString())) },
        )
    }
}

@Composable
private fun SignInError.message(): String = when (this) {
    is SignInError.InvalidCredentials -> stringResource(Res.string.login_error_invalid_credentials)
    is SignInError.Network -> stringResource(Res.string.login_error_network)
    is SignInError.EndpointNotConfigured -> stringResource(Res.string.login_error_endpoint_not_configured)
    is SignInError.ServiceUnavailable -> stringResource(Res.string.login_error_service_unavailable)
    is SignInError.TooManyRequests ->
        if (retryAfterSeconds != null) {
            stringResource(Res.string.login_error_too_many_requests_seconds, retryAfterSeconds)
        } else {
            stringResource(Res.string.login_error_too_many_requests)
        }
    is SignInError.Unknown -> stringResource(Res.string.login_error_unknown)
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        SignInScreen(uiState = SignInUiState(error = SignInError.InvalidCredentials))
    }
}

@Composable
@Preview(widthDp = 1280, heightDp = 800)
private fun PreviewWide() {
    VelorTheme {
        CompositionLocalProvider(LocalWindowWidthClass provides WindowWidthClass.Expanded) {
            SignInScreen(uiState = SignInUiState())
        }
    }
}
