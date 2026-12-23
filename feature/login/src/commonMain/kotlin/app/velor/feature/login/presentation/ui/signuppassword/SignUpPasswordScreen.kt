package app.velor.feature.login.presentation.ui.signuppassword

import app.velor.core.designsystem.component.field.FieldError
import app.velor.core.designsystem.component.field.Field
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.auth.util.passwordRequirements
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonSize
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.textfield.PasswordTextField
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.login.presentation.ui.component.LegalText
import app.velor.feature.login.presentation.ui.component.LoginLayout
import app.velor.feature.login.presentation.ui.lastaccess.LastAccessState
import app.velor.feature.login.presentation.ui.signuppassword.viewmodel.SignUpPasswordError
import app.velor.feature.login.presentation.ui.signuppassword.viewmodel.SignUpPasswordIntent
import app.velor.feature.login.presentation.ui.signuppassword.viewmodel.SignUpPasswordIntentReceiver
import app.velor.feature.login.presentation.ui.signuppassword.viewmodel.SignUpPasswordUiEvent
import app.velor.feature.login.presentation.ui.signuppassword.viewmodel.SignUpPasswordUiState
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_error_email_in_use
import app.velor.feature.login.resources.login_error_email_in_use_action
import app.velor.feature.login.resources.login_error_endpoint_not_configured
import app.velor.feature.login.resources.login_error_network
import app.velor.feature.login.resources.login_error_service_unavailable
import app.velor.feature.login.resources.login_error_too_many_requests
import app.velor.feature.login.resources.login_error_too_many_requests_seconds
import app.velor.feature.login.resources.login_error_unknown
import app.velor.feature.login.resources.login_error_weak_password
import app.velor.feature.login.resources.login_password_label
import app.velor.feature.login.resources.login_requirement_length
import app.velor.feature.login.resources.login_requirement_letter
import app.velor.feature.login.resources.login_requirement_met
import app.velor.feature.login.resources.login_requirement_not_met
import app.velor.feature.login.resources.login_requirement_number
import app.velor.feature.login.resources.login_sign_up_button
import app.velor.feature.login.resources.login_sign_up_password_title
import app.velor.feature.login.resources.login_sign_up_terms
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DsRes
import app.velor.core.designsystem.resources.ic_check

private const val STEP = 2
private val requirementBarHeight = VelorTheme.spacing.xxs
private val requirementIconSize = VelorTheme.sizing.iconSm
private val requirementCheckSize = VelorTheme.spacing.sm

@Composable
internal fun SignUpPasswordScreen(
    displayName: String,
    email: String,
    uiState: SignUpPasswordUiState,
    uiEvent: Flow<SignUpPasswordUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<SignUpPasswordIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    onBack: () -> Unit = {},
    lastAccess: LastAccessState = LastAccessState.Sample,
) {
    val password = remember { TextFieldState() }
    val requirements by remember { derivedStateOf { passwordRequirements(password.text.toString()) } }
    val submit = {
        if (requirements.allMet && !uiState.isLoading) {
            onExecuteIntent(SignUpPasswordIntent.SignUp(displayName, email, password.text.toString()))
        }
    }

    UiEventsObserver(uiEvent) { event ->
        when (event) {
            is SignUpPasswordUiEvent.NavigateTo -> onNavigate(event.navigationModel)
        }
    }
    LaunchedEffect(password) {
        snapshotFlow { password.text.toString() }
            .drop(1)
            .collect { onExecuteIntent(SignUpPasswordIntent.ClearError) }
    }

    LoginLayout(
        title = stringResource(Res.string.login_sign_up_password_title),
        step = STEP,
        lastAccess = lastAccess,
        onBack = onBack,
    ) {
        Field(label = stringResource(Res.string.login_password_label)) { fieldModifier ->
            PasswordTextField(
                modifier = Modifier.fillMaxWidth().then(fieldModifier),
                state = password,
                enabled = !uiState.isLoading,
                isError = uiState.error is SignUpPasswordError.WeakPassword,
                onKeyboardAction = KeyboardActionHandler { submit() },
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            Requirement(
                modifier = Modifier.weight(1f),
                text = stringResource(Res.string.login_requirement_length),
                met = requirements.hasMinLength,
            )
            Requirement(
                modifier = Modifier.weight(1f),
                text = stringResource(Res.string.login_requirement_letter),
                met = requirements.hasLetter,
            )
            Requirement(
                modifier = Modifier.weight(1f),
                text = stringResource(Res.string.login_requirement_number),
                met = requirements.hasNumber,
            )
        }
        uiState.error?.let { error ->
            FieldError(text = error.message())
            if (error is SignUpPasswordError.EmailAlreadyInUse) {
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    text = stringResource(Res.string.login_error_email_in_use_action),
                    variant = ButtonVariant.Secondary,
                    onClick = { onExecuteIntent(SignUpPasswordIntent.OpenSignIn) },
                )
            }
        }
        Button(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(Res.string.login_sign_up_button),
            size = ButtonSize.Large,
            enabled = requirements.allMet,
            loading = uiState.isLoading,
            onClick = { submit() },
        )
        LegalText(
            template = Res.string.login_sign_up_terms,
            termsUrl = uiState.termsUrl,
            privacyUrl = uiState.privacyUrl,
        )
    }
}

@Composable
private fun Requirement(modifier: Modifier = Modifier, text: String, met: Boolean) {
    val colors = VelorTheme.colors
    val state = stringResource(if (met) Res.string.login_requirement_met else Res.string.login_requirement_not_met)
    Column(
        modifier = modifier.semantics(mergeDescendants = true) { stateDescription = state },
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(requirementBarHeight)
                .background(if (met) colors.income else colors.line, RoundedCornerShape(VelorTheme.radius.full)),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
            Box(
                modifier = Modifier
                    .size(requirementIconSize)
                    .background(
                        color = if (met) colors.income else colors.surface2,
                        shape = RoundedCornerShape(VelorTheme.radius.full),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (met) {
                    Icon(
                        modifier = Modifier.size(requirementCheckSize),
                        painter = painterResource(DsRes.drawable.ic_check),
                        contentDescription = null,
                        tint = Color.White,
                    )
                }
            }
            Text(
                modifier = Modifier.weight(1f),
                text = text,
                variant = TextVariant.Caption,
                color = if (met) colors.ink else colors.muted,
            )
        }
    }
}

@Composable
private fun SignUpPasswordError.message(): String = when (this) {
    is SignUpPasswordError.EmailAlreadyInUse -> stringResource(Res.string.login_error_email_in_use)
    is SignUpPasswordError.WeakPassword -> stringResource(Res.string.login_error_weak_password)
    is SignUpPasswordError.Network -> stringResource(Res.string.login_error_network)
    is SignUpPasswordError.EndpointNotConfigured -> stringResource(Res.string.login_error_endpoint_not_configured)
    is SignUpPasswordError.ServiceUnavailable -> stringResource(Res.string.login_error_service_unavailable)
    is SignUpPasswordError.TooManyRequests ->
        if (retryAfterSeconds != null) {
            stringResource(Res.string.login_error_too_many_requests_seconds, retryAfterSeconds)
        } else {
            stringResource(Res.string.login_error_too_many_requests)
        }
    is SignUpPasswordError.Unknown -> stringResource(Res.string.login_error_unknown)
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        SignUpPasswordScreen(
            displayName = "Ana",
            email = "ana@email.com",
            uiState = SignUpPasswordUiState(error = SignUpPasswordError.EmailAlreadyInUse),
        )
    }
}

@Composable
@Preview(widthDp = 1280, heightDp = 800)
private fun PreviewWide() {
    VelorTheme {
        CompositionLocalProvider(LocalWindowWidthClass provides WindowWidthClass.Expanded) {
            SignUpPasswordScreen(displayName = "Ana", email = "ana@email.com", uiState = SignUpPasswordUiState())
        }
    }
}
