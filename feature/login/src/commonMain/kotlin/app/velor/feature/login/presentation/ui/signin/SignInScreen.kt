package app.velor.feature.login.presentation.ui.signin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.button.enums.ButtonSize
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.textfield.PasswordTextField
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.designsystem.component.toast.rememberToastState
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.login.presentation.ui.component.LoginLayout
import app.velor.feature.login.presentation.ui.signin.viewmodel.SignInError
import app.velor.feature.login.presentation.ui.signin.viewmodel.SignInIntent
import app.velor.feature.login.presentation.ui.signin.viewmodel.SignInIntentReceiver
import app.velor.feature.login.presentation.ui.signin.viewmodel.SignInUiEvent
import app.velor.feature.login.presentation.ui.signin.viewmodel.SignInUiState
import app.velor.feature.login.presentation.util.isValidEmail
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_caption_sign_in
import app.velor.feature.login.resources.login_email_label
import app.velor.feature.login.resources.login_email_placeholder
import app.velor.feature.login.resources.login_error_endpoint_not_configured
import app.velor.feature.login.resources.login_error_invalid_credentials
import app.velor.feature.login.resources.login_error_network
import app.velor.feature.login.resources.login_error_too_many_requests
import app.velor.feature.login.resources.login_error_too_many_requests_seconds
import app.velor.feature.login.resources.login_error_unknown
import app.velor.feature.login.resources.login_forgot_password
import app.velor.feature.login.resources.login_no_account
import app.velor.feature.login.resources.login_password_label
import app.velor.feature.login.resources.login_sign_in_back_label
import app.velor.feature.login.resources.login_sign_in_button
import app.velor.feature.login.resources.login_sign_in_subtitle
import app.velor.feature.login.resources.login_sign_in_title
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.runtime.snapshotFlow
import app.velor.core.designsystem.resources.Res as DsRes
import app.velor.core.designsystem.resources.ic_back
import app.velor.core.designsystem.resources.toolbar_back_button_content_description

@Composable
internal fun SignInScreen(
    uiState: SignInUiState,
    uiEvent: Flow<SignInUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<SignInIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    onBack: () -> Unit = {},
) {
    val toastState = rememberToastState()
    val scope = rememberCoroutineScope()
    val email = rememberTextFieldState()
    val password = remember { TextFieldState() }
    val canSubmit by remember {
        derivedStateOf { email.text.toString().isValidEmail() && password.text.isNotEmpty() }
    }
    val submit = {
        if (canSubmit && !uiState.isLoading) {
            onExecuteIntent(SignInIntent.SignIn(email.text.toString(), password.text.toString()))
        }
    }

    UiEventsObserver(uiEvent) { event ->
        when (event) {
            is SignInUiEvent.NavigateTo -> onNavigate(event.navigationModel)
            is SignInUiEvent.ShowToast -> scope.launch {
                val message = getString(event.message, *event.formatArgs.toTypedArray())
                toastState.show(message = message, kind = event.kind)
            }
        }
    }
    LaunchedEffect(email, password) {
        snapshotFlow { email.text.toString() to password.text.toString() }
            .drop(1)
            .collect { onExecuteIntent(SignInIntent.ClearError) }
    }

    LoginLayout(
        title = stringResource(Res.string.login_sign_in_title),
        subtitle = stringResource(Res.string.login_sign_in_subtitle),
        caption = stringResource(Res.string.login_caption_sign_in),
        toastState = toastState,
    ) {
        BackRow(onBack = onBack)
        val hasError = uiState.error != null
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small)) {
            Text(text = stringResource(Res.string.login_email_label), variant = TextVariant.Kicker)
            TextField(
                modifier = Modifier.fillMaxWidth(),
                state = email,
                placeholderText = stringResource(Res.string.login_email_placeholder),
                enabled = !uiState.isLoading,
                isError = hasError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small)) {
            Text(text = stringResource(Res.string.login_password_label), variant = TextVariant.Kicker)
            PasswordTextField(
                modifier = Modifier.fillMaxWidth(),
                state = password,
                enabled = !uiState.isLoading,
                isError = hasError,
                onKeyboardAction = KeyboardActionHandler { submit() },
            )
        }
        uiState.error?.let {
            Text(text = it.message(), variant = TextVariant.BodySmall, color = VelorTheme.colors.expense)
        }
        Button(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(Res.string.login_sign_in_button),
            size = ButtonSize.Large,
            enabled = canSubmit,
            loading = uiState.isLoading,
            onClick = { submit() },
        )
        Button(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(Res.string.login_forgot_password),
            variant = ButtonVariant.Ghost,
            enabled = !uiState.isLoading,
            onClick = { onExecuteIntent(SignInIntent.ForgotPassword(email.text.toString())) },
        )
        Button(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(Res.string.login_no_account),
            variant = ButtonVariant.Ghost,
            enabled = !uiState.isLoading,
            onClick = { onExecuteIntent(SignInIntent.OpenSignUp) },
        )
    }
}

@Composable
private fun BackRow(onBack: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small),
    ) {
        IconButton(onClick = onBack) {
            Icon(
                painter = painterResource(DsRes.drawable.ic_back),
                contentDescription = stringResource(DsRes.string.toolbar_back_button_content_description),
            )
        }
        Text(text = stringResource(Res.string.login_sign_in_back_label), variant = TextVariant.Kicker)
    }
}

@Composable
private fun SignInError.message(): String = when (this) {
    is SignInError.InvalidCredentials -> stringResource(Res.string.login_error_invalid_credentials)
    is SignInError.Network -> stringResource(Res.string.login_error_network)
    is SignInError.EndpointNotConfigured -> stringResource(Res.string.login_error_endpoint_not_configured)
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
