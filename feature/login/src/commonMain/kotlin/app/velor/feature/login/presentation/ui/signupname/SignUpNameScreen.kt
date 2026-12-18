package app.velor.feature.login.presentation.ui.signupname

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonSize
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.login.presentation.ui.component.LoginBackRow
import app.velor.feature.login.presentation.ui.component.LoginLayout
import app.velor.feature.login.presentation.ui.signupname.viewmodel.SignUpNameIntent
import app.velor.feature.login.presentation.ui.signupname.viewmodel.SignUpNameIntentReceiver
import app.velor.feature.login.presentation.ui.signupname.viewmodel.SignUpNameUiEvent
import app.velor.feature.login.presentation.util.isValidDisplayName
import app.velor.feature.login.presentation.util.isValidEmail
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_caption_sign_up
import app.velor.feature.login.resources.login_continue
import app.velor.feature.login.resources.login_email_label
import app.velor.feature.login.resources.login_email_placeholder
import app.velor.feature.login.resources.login_have_account
import app.velor.feature.login.resources.login_name_label
import app.velor.feature.login.resources.login_name_placeholder
import app.velor.feature.login.resources.login_sign_up_name_hint
import app.velor.feature.login.resources.login_sign_up_name_subtitle
import app.velor.feature.login.resources.login_sign_up_name_title
import app.velor.feature.login.resources.login_step_label
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.compose.resources.stringResource

private const val STEP = 1

@Composable
internal fun SignUpNameScreen(
    uiEvent: Flow<SignUpNameUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<SignUpNameIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    onBack: () -> Unit = {},
) {
    val name = rememberTextFieldState()
    val email = rememberTextFieldState()
    val canSubmit by remember {
        derivedStateOf { name.text.toString().isValidDisplayName() && email.text.toString().isValidEmail() }
    }
    val submit = {
        if (canSubmit) onExecuteIntent(SignUpNameIntent.Continue(name.text.toString(), email.text.toString()))
    }

    UiEventsObserver(uiEvent) { event ->
        when (event) {
            is SignUpNameUiEvent.NavigateTo -> onNavigate(event.navigationModel)
        }
    }

    LoginLayout(
        title = stringResource(Res.string.login_sign_up_name_title),
        subtitle = stringResource(Res.string.login_sign_up_name_subtitle),
        caption = stringResource(Res.string.login_caption_sign_up, STEP),
        step = STEP,
    ) {
        LoginBackRow(label = stringResource(Res.string.login_step_label, STEP), onBack = onBack)
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small)) {
            Text(text = stringResource(Res.string.login_name_label), variant = TextVariant.Kicker)
            TextField(
                modifier = Modifier.fillMaxWidth(),
                state = name,
                placeholderText = stringResource(Res.string.login_name_placeholder),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small)) {
            Text(text = stringResource(Res.string.login_email_label), variant = TextVariant.Kicker)
            TextField(
                modifier = Modifier.fillMaxWidth(),
                state = email,
                placeholderText = stringResource(Res.string.login_email_placeholder),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                onKeyboardAction = KeyboardActionHandler { submit() },
            )
        }
        Text(
            text = stringResource(Res.string.login_sign_up_name_hint),
            variant = TextVariant.Caption,
            color = VelorTheme.colors.muted,
        )
        Button(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(Res.string.login_continue),
            size = ButtonSize.Large,
            enabled = canSubmit,
            onClick = { submit() },
        )
        Button(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(Res.string.login_have_account),
            variant = ButtonVariant.Ghost,
            onClick = { onExecuteIntent(SignUpNameIntent.OpenSignIn) },
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        SignUpNameScreen()
    }
}

@Composable
@Preview(widthDp = 1280, heightDp = 800)
private fun PreviewWide() {
    VelorTheme {
        CompositionLocalProvider(LocalWindowWidthClass provides WindowWidthClass.Expanded) {
            SignUpNameScreen()
        }
    }
}
