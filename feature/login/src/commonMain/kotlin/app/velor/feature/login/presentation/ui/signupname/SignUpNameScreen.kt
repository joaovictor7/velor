package app.velor.feature.login.presentation.ui.signupname

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import app.velor.core.designsystem.component.field.Field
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
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.designsystem.component.textfield.capitalizeFirst
import app.velor.core.designsystem.component.textfield.capitalizeFirstLetter
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.extension.rememberExpandedWindowInitialFocus
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.domain.util.isValidDisplayName
import app.velor.core.domain.util.isValidEmail
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.login.presentation.ui.component.LoginLayout
import app.velor.feature.login.presentation.ui.lastaccess.LastAccessState
import app.velor.feature.login.presentation.ui.signupname.viewmodel.SignUpNameIntent
import app.velor.feature.login.presentation.ui.signupname.viewmodel.SignUpNameIntentReceiver
import app.velor.feature.login.presentation.ui.signupname.viewmodel.SignUpNameUiEvent
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_continue
import app.velor.feature.login.resources.login_create_account
import app.velor.feature.login.resources.login_email_label
import app.velor.feature.login.resources.login_error_invalid_email
import app.velor.feature.login.resources.login_name_label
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
    lastAccess: LastAccessState = LastAccessState.Sample,
) {
    val name = rememberTextFieldState()
    val email = rememberTextFieldState()
    val canSubmit by remember {
        derivedStateOf { name.text.toString().isValidDisplayName() && email.text.toString().isValidEmail() }
    }
    val submit = {
        val typedName = name.text.toString().capitalizeFirst()
        if (canSubmit) onExecuteIntent(SignUpNameIntent.Continue(typedName, email.text.toString()))
    }

    var rejectedEmail by rememberSaveable { mutableStateOf<String?>(null) }
    val invalidEmail = stringResource(Res.string.login_error_invalid_email)
    val emailError by remember(invalidEmail) {
        derivedStateOf { invalidEmail.takeIf { email.text.toString() == rejectedEmail } }
    }
    val focusManager = LocalFocusManager.current
    val expanded = LocalWindowWidthClass.current == WindowWidthClass.Expanded
    val nameFocus = rememberExpandedWindowInitialFocus()

    UiEventsObserver(uiEvent) { event ->
        when (event) {
            is SignUpNameUiEvent.NavigateTo -> onNavigate(event.navigationModel)
        }
    }

    LoginLayout(
        title = stringResource(Res.string.login_create_account),
        step = STEP,
        lastAccess = lastAccess,
        onBack = onBack,
    ) {
        Field(label = stringResource(Res.string.login_name_label)) { fieldModifier ->
            TextField(
                modifier = Modifier.fillMaxWidth().focusRequester(nameFocus).then(fieldModifier),
                state = name,
                outputTransformation = remember { capitalizeFirstLetter() },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
            )
        }
        Field(label = stringResource(Res.string.login_email_label), error = emailError) { fieldModifier ->
            TextField(
                modifier = Modifier.fillMaxWidth().then(fieldModifier),
                state = email,
                isError = emailError != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Go),
                onKeyboardAction = KeyboardActionHandler {
                    val typed = email.text.toString()
                    when {
                        !typed.isValidEmail() -> rejectedEmail = typed
                        !expanded -> submit()
                        canSubmit -> {
                            focusManager.clearFocus()
                            submit()
                        }
                        else -> nameFocus.requestFocus()
                    }
                },
            )
        }
        Button(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(Res.string.login_continue),
            size = ButtonSize.Large,
            enabled = canSubmit,
            onClick = { submit() },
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
