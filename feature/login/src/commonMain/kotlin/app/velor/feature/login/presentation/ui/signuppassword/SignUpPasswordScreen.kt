package app.velor.feature.login.presentation.ui.signuppassword

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.rememberTextFieldState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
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
import app.velor.feature.login.presentation.ui.component.LoginBackRow
import app.velor.feature.login.presentation.ui.component.LoginLayout
import app.velor.feature.login.presentation.ui.signuppassword.viewmodel.SignUpPasswordError
import app.velor.feature.login.presentation.ui.signuppassword.viewmodel.SignUpPasswordIntent
import app.velor.feature.login.presentation.ui.signuppassword.viewmodel.SignUpPasswordIntentReceiver
import app.velor.feature.login.presentation.ui.signuppassword.viewmodel.SignUpPasswordUiEvent
import app.velor.feature.login.presentation.ui.signuppassword.viewmodel.SignUpPasswordUiState
import app.velor.feature.login.presentation.util.PasswordStrength
import app.velor.feature.login.presentation.util.passwordRequirements
import app.velor.feature.login.presentation.util.passwordStrength
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_caption_sign_up
import app.velor.feature.login.resources.login_change
import app.velor.feature.login.resources.login_error_email_in_use
import app.velor.feature.login.resources.login_error_email_in_use_action
import app.velor.feature.login.resources.login_error_endpoint_not_configured
import app.velor.feature.login.resources.login_error_network
import app.velor.feature.login.resources.login_error_too_many_requests
import app.velor.feature.login.resources.login_error_too_many_requests_seconds
import app.velor.feature.login.resources.login_error_unknown
import app.velor.feature.login.resources.login_error_weak_password
import app.velor.feature.login.resources.login_new_password_label
import app.velor.feature.login.resources.login_requirement_length
import app.velor.feature.login.resources.login_requirement_letter
import app.velor.feature.login.resources.login_requirement_number
import app.velor.feature.login.resources.login_sign_up_button
import app.velor.feature.login.resources.login_sign_up_password_subtitle
import app.velor.feature.login.resources.login_sign_up_password_title
import app.velor.feature.login.resources.login_sign_up_terms
import app.velor.feature.login.resources.login_step_label
import app.velor.feature.login.resources.login_strength_good
import app.velor.feature.login.resources.login_strength_label
import app.velor.feature.login.resources.login_strength_strong
import app.velor.feature.login.resources.login_strength_weak
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DsRes
import app.velor.core.designsystem.resources.ic_check

private const val STEP = 2
private const val STRENGTH_BARS = 3
private val strengthBarHeight = 4.dp
private val strengthBarGap = 6.dp
private val requirementIconSize = 20.dp
private val requirementCheckSize = 14.dp

@Composable
internal fun SignUpPasswordScreen(
    displayName: String,
    email: String,
    uiState: SignUpPasswordUiState,
    uiEvent: Flow<SignUpPasswordUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<SignUpPasswordIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    onBack: () -> Unit = {},
) {
    val password = rememberTextFieldState()
    val requirements by remember { derivedStateOf { passwordRequirements(password.text.toString()) } }
    val strength by remember { derivedStateOf { passwordStrength(password.text.toString()) } }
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
        subtitle = stringResource(Res.string.login_sign_up_password_subtitle),
        caption = stringResource(Res.string.login_caption_sign_up, STEP),
        step = STEP,
    ) {
        LoginBackRow(label = stringResource(Res.string.login_step_label, STEP), onBack = onBack)
        EmailChip(email = email, enabled = !uiState.isLoading, onChange = onBack)
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small)) {
            Text(text = stringResource(Res.string.login_new_password_label), variant = TextVariant.Kicker)
            PasswordTextField(
                modifier = Modifier.fillMaxWidth(),
                state = password,
                enabled = !uiState.isLoading,
                isError = uiState.error is SignUpPasswordError.WeakPassword,
                onKeyboardAction = KeyboardActionHandler { submit() },
            )
        }
        StrengthIndicator(strength = strength)
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small)) {
            Requirement(text = stringResource(Res.string.login_requirement_length), met = requirements.hasMinLength)
            Requirement(text = stringResource(Res.string.login_requirement_letter), met = requirements.hasLetter)
            Requirement(text = stringResource(Res.string.login_requirement_number), met = requirements.hasNumber)
        }
        uiState.error?.let { error ->
            Text(text = error.message(), variant = TextVariant.BodySmall, color = VelorTheme.colors.expense)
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
        Text(
            text = stringResource(Res.string.login_sign_up_terms),
            variant = TextVariant.Caption,
            color = VelorTheme.colors.muted,
        )
    }
}

@Composable
private fun EmailChip(email: String, enabled: Boolean, onChange: () -> Unit) {
    val colors = VelorTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(VelorTheme.radius.large))
            .background(colors.surface2)
            .padding(start = VelorTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small),
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = email,
            variant = TextVariant.MonoSmall,
            maxLines = 1,
        )
        Button(
            text = stringResource(Res.string.login_change),
            variant = ButtonVariant.Ghost,
            enabled = enabled,
            onClick = onChange,
        )
    }
}

@Composable
private fun StrengthIndicator(strength: PasswordStrength) {
    val colors = VelorTheme.colors
    val level = strength.ordinal
    val activeColor = when (strength) {
        PasswordStrength.Weak -> colors.expense
        PasswordStrength.Good -> colors.accent
        else -> colors.income
    }
    val label = when (strength) {
        PasswordStrength.Empty -> Res.string.login_strength_label
        PasswordStrength.Weak -> Res.string.login_strength_weak
        PasswordStrength.Good -> Res.string.login_strength_good
        PasswordStrength.Strong -> Res.string.login_strength_strong
    }
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small)) {
        Row(horizontalArrangement = Arrangement.spacedBy(strengthBarGap)) {
            for (index in 1..STRENGTH_BARS) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(strengthBarHeight)
                        .background(
                            color = if (index <= level) activeColor else colors.line,
                            shape = RoundedCornerShape(strengthBarHeight / 2),
                        ),
                )
            }
        }
        Text(text = stringResource(label), variant = TextVariant.Caption, color = colors.muted)
    }
}

@Composable
private fun Requirement(text: String, met: Boolean) {
    val colors = VelorTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small),
    ) {
        Box(
            modifier = Modifier
                .size(requirementIconSize)
                .background(if (met) colors.income else colors.surface2, RoundedCornerShape(VelorTheme.radius.full)),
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
            text = text,
            variant = TextVariant.BodySmall,
            color = if (met) colors.ink else colors.muted,
        )
    }
}

@Composable
private fun SignUpPasswordError.message(): String = when (this) {
    is SignUpPasswordError.EmailAlreadyInUse -> stringResource(Res.string.login_error_email_in_use)
    is SignUpPasswordError.WeakPassword -> stringResource(Res.string.login_error_weak_password)
    is SignUpPasswordError.Network -> stringResource(Res.string.login_error_network)
    is SignUpPasswordError.EndpointNotConfigured -> stringResource(Res.string.login_error_endpoint_not_configured)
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
