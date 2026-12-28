package app.velor.feature.login.presentation.ui.welcome

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.SocialButton
import app.velor.core.designsystem.component.button.enums.ButtonSize
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalAppTheme
import app.velor.core.designsystem.composition.LocalToastState
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.extension.isDarkMode
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.domain.model.auth.GoogleCredentialResult
import app.velor.core.security.google.GoogleOfficialButton
import app.velor.core.security.google.GoogleButtonStatus
import app.velor.core.security.google.googleOfficialButtonSupported
import app.velor.core.security.google.rememberGoogleCredentialRequester
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.login.presentation.ui.component.KeepSignedInRow
import app.velor.feature.login.presentation.ui.component.LegalText
import app.velor.feature.login.presentation.ui.component.LoginLayout
import app.velor.feature.login.presentation.ui.component.UnsentChangesNotice
import app.velor.feature.login.presentation.ui.lastaccess.LastAccessState
import app.velor.feature.login.presentation.ui.welcome.viewmodel.WelcomeIntent
import app.velor.feature.login.presentation.ui.welcome.viewmodel.WelcomeIntentReceiver
import app.velor.feature.login.presentation.ui.welcome.viewmodel.WelcomeUiEvent
import app.velor.feature.login.presentation.ui.welcome.viewmodel.WelcomeUiState
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_continue_google
import app.velor.feature.login.resources.login_create_account
import app.velor.feature.login.resources.login_dev_server_open
import app.velor.feature.login.resources.login_sign_in_button
import app.velor.feature.login.resources.login_social_coming_soon
import app.velor.feature.login.resources.login_terms_privacy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DsRes
import app.velor.core.designsystem.resources.ic_config_filled
import app.velor.core.designsystem.resources.ic_google

private val devServerTouchSize = VelorTheme.sizing.controlXs
private val devServerIconSize = VelorTheme.sizing.iconMd
private val googleButtonHeight = VelorTheme.sizing.controlMd

@Composable
internal fun WelcomeScreen(
    uiState: WelcomeUiState,
    uiEvent: Flow<WelcomeUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<WelcomeIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    lastAccess: LastAccessState = LastAccessState.Sample,
) {
    var leaving by remember { mutableStateOf(false) }
    UiEventsObserver(uiEvent) {
        when (it) {
            is WelcomeUiEvent.NavigateTo -> {
                leaving = true
                onNavigate(it.navigationModel)
            }
        }
    }
    val googleRequester = rememberGoogleCredentialRequester()
    LoginLayout(
        lastAccess = lastAccess,
        showPreview = true,
        heroAction = if (uiState.showDevServer) {
            { DevServerButton(onClick = { onExecuteIntent(WelcomeIntent.OpenDevServer) }) }
        } else {
            null
        },
        footer = {
            UnsentChangesNotice(count = uiState.unsentChanges, modifier = Modifier.fillMaxWidth())
            if (uiState.keepSignedInAvailable) {
                KeepSignedInRow(
                    checked = uiState.keepSignedIn,
                    enabled = !uiState.googleLoading && !uiState.keepSignedInLocked,
                    onCheckedChange = { onExecuteIntent(WelcomeIntent.SetKeepSignedIn(it)) },
                )
            }
            Button(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(Res.string.login_sign_in_button),
                size = ButtonSize.Large,
                onClick = { onExecuteIntent(WelcomeIntent.OpenSignIn) },
            )
            val googleNonce = uiState.googleNonce
            if (googleOfficialButtonSupported && uiState.googleAvailable && googleNonce != null) {
                if (uiState.googleLoading) {
                    GoogleSocialButton(uiState = uiState, onClick = {})
                } else {
                    GoogleOfficialButton(
                        modifier = Modifier.height(googleButtonHeight),
                        nonce = googleNonce,
                        dark = LocalAppTheme.current.isDarkMode,
                        visible = !leaving && LocalToastState.current?.current == null,
                        onResult = { onExecuteIntent(WelcomeIntent.CompleteGoogleSignIn(it)) },
                        fallback = { status ->
                            GoogleSocialButton(
                                uiState = uiState,
                                loading = status == GoogleButtonStatus.Loading,
                                onClick = {
                                    val unavailable = GoogleCredentialResult.Unavailable
                                    onExecuteIntent(WelcomeIntent.CompleteGoogleSignIn(unavailable))
                                },
                            )
                        },
                    )
                }
            } else {
                GoogleSocialButton(
                    uiState = uiState,
                    onClick = { onExecuteIntent(WelcomeIntent.SignInWithGoogle(googleRequester)) },
                )
            }
            if (!uiState.googleAvailable) {
                Text(
                    modifier = Modifier.fillMaxWidth(),
                    text = stringResource(Res.string.login_social_coming_soon),
                    variant = TextVariant.Caption,
                    color = VelorTheme.colors.muted,
                    textAlign = TextAlign.Center,
                )
            }
            Button(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(Res.string.login_create_account),
                variant = ButtonVariant.Ghost,
                onClick = { onExecuteIntent(WelcomeIntent.OpenSignUp) },
            )
            LegalText(
                modifier = Modifier.fillMaxWidth(),
                template = Res.string.login_terms_privacy,
                termsUrl = uiState.termsUrl,
                privacyUrl = uiState.privacyUrl,
                textAlign = TextAlign.Center,
            )
        },
    )
}

@Composable
private fun GoogleSocialButton(uiState: WelcomeUiState, onClick: () -> Unit, loading: Boolean = uiState.googleLoading) {
    SocialButton(
        modifier = Modifier.fillMaxWidth(),
        text = stringResource(Res.string.login_continue_google),
        logo = painterResource(DsRes.drawable.ic_google),
        enabled = uiState.googleAvailable,
        loading = loading,
        onClick = onClick,
    )
}

@Composable
private fun DevServerButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .offset(x = (devServerTouchSize - devServerIconSize) / 2)
            .size(devServerTouchSize)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            modifier = Modifier.size(devServerIconSize),
            painter = painterResource(DsRes.drawable.ic_config_filled),
            contentDescription = stringResource(Res.string.login_dev_server_open),
            tint = VelorTheme.colors.heroMuted,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        WelcomeScreen(uiState = WelcomeUiState(showDevServer = true))
    }
}

@Composable
@Preview(widthDp = 1280, heightDp = 800)
private fun PreviewWide() {
    VelorTheme {
        CompositionLocalProvider(LocalWindowWidthClass provides WindowWidthClass.Expanded) {
            WelcomeScreen(uiState = WelcomeUiState())
        }
    }
}
