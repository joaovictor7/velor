package app.velor.feature.login.presentation.ui.checkemail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonSize
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.card.Card
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.core.designsystem.component.toast.rememberToastState
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.login.presentation.ui.checkemail.viewmodel.CheckEmailIntent
import app.velor.feature.login.presentation.ui.checkemail.viewmodel.CheckEmailIntentReceiver
import app.velor.feature.login.presentation.ui.checkemail.viewmodel.CheckEmailUiEvent
import app.velor.feature.login.presentation.ui.checkemail.viewmodel.CheckEmailUiState
import app.velor.feature.login.presentation.ui.component.LoginLayout
import app.velor.feature.login.presentation.util.formatCountdown
import app.velor.feature.login.presentation.util.rememberMailAppOpener
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.ic_login_mail
import app.velor.feature.login.resources.login_caption_sign_up
import app.velor.feature.login.resources.login_check_email_instructions
import app.velor.feature.login.resources.login_check_email_not_verified
import app.velor.feature.login.resources.login_check_email_sent_to
import app.velor.feature.login.resources.login_check_email_subtitle
import app.velor.feature.login.resources.login_check_email_title
import app.velor.feature.login.resources.login_confirmed
import app.velor.feature.login.resources.login_open_email_app
import app.velor.feature.login.resources.login_resend_email
import app.velor.feature.login.resources.login_resend_in
import app.velor.feature.login.resources.login_toast_no_email_app
import app.velor.feature.login.resources.login_use_other_email
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val STEP = 3
private val iconCircleSize = 52.dp
private val iconSize = 26.dp

@Composable
internal fun CheckEmailScreen(
    uiState: CheckEmailUiState,
    uiEvent: Flow<CheckEmailUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<CheckEmailIntentReceiver>) -> Unit = {},
) {
    val toastState = rememberToastState()
    val scope = rememberCoroutineScope()
    val mailAppOpener = rememberMailAppOpener()
    val resendEnabled = uiState.resendSeconds == 0 && !uiState.isBusy

    UiEventsObserver(uiEvent) { event ->
        when (event) {
            is CheckEmailUiEvent.ShowToast -> scope.launch {
                val message = getString(event.message, *event.formatArgs.toTypedArray())
                toastState.show(message = message, kind = event.kind)
            }
        }
    }

    LoginLayout(
        title = stringResource(Res.string.login_check_email_title),
        subtitle = stringResource(Res.string.login_check_email_subtitle),
        caption = stringResource(Res.string.login_caption_sign_up, STEP),
        step = STEP,
        toastState = toastState,
    ) {
        EmailCard(email = uiState.email)
        if (uiState.showNotVerifiedNote) {
            Text(
                text = stringResource(Res.string.login_check_email_not_verified),
                variant = TextVariant.BodySmall,
                color = VelorTheme.colors.expense,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small)) {
            if (mailAppOpener != null) {
                Button(
                    modifier = Modifier.weight(1f),
                    text = stringResource(Res.string.login_open_email_app),
                    variant = ButtonVariant.Secondary,
                    onClick = {
                        if (!mailAppOpener.open()) {
                            scope.launch {
                                toastState.show(
                                    message = getString(Res.string.login_toast_no_email_app),
                                    kind = ToastKind.Error,
                                )
                            }
                        }
                    },
                )
            }
            Button(
                modifier = Modifier.weight(1f),
                text = if (uiState.resendSeconds > 0) {
                    stringResource(Res.string.login_resend_in, formatCountdown(uiState.resendSeconds))
                } else {
                    stringResource(Res.string.login_resend_email)
                },
                variant = ButtonVariant.Secondary,
                enabled = resendEnabled,
                loading = uiState.isResending,
                onClick = { onExecuteIntent(CheckEmailIntent.Resend) },
            )
        }
        Button(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(Res.string.login_confirmed),
            size = ButtonSize.Large,
            enabled = !uiState.isBusy || uiState.isConfirming,
            loading = uiState.isConfirming,
            onClick = { onExecuteIntent(CheckEmailIntent.Confirm) },
        )
        Button(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(Res.string.login_use_other_email),
            variant = ButtonVariant.Ghost,
            enabled = !uiState.isBusy,
            onClick = { onExecuteIntent(CheckEmailIntent.UseOtherEmail) },
        )
    }
}

@Composable
private fun EmailCard(email: String) {
    val colors = VelorTheme.colors
    Card {
        Column(
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.medium),
        ) {
            Box(
                modifier = Modifier.size(iconCircleSize).background(colors.surface2, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    modifier = Modifier.size(iconSize),
                    painter = painterResource(Res.drawable.ic_login_mail),
                    contentDescription = null,
                    tint = colors.accent,
                )
            }
            Text(
                text = stringResource(Res.string.login_check_email_sent_to),
                variant = TextVariant.BodySmall,
                color = colors.muted,
            )
            Text(text = email, variant = TextVariant.BodyMedium)
            Text(
                text = stringResource(Res.string.login_check_email_instructions),
                variant = TextVariant.BodySmall,
                color = colors.muted,
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        CheckEmailScreen(uiState = CheckEmailUiState(email = "ana@email.com", resendSeconds = 42))
    }
}

@Composable
@Preview(widthDp = 1280, heightDp = 800)
private fun PreviewWide() {
    VelorTheme {
        CompositionLocalProvider(LocalWindowWidthClass provides WindowWidthClass.Expanded) {
            CheckEmailScreen(
                uiState = CheckEmailUiState(email = "ana@email.com", resendSeconds = 0, showNotVerifiedNote = true),
            )
        }
    }
}
