package app.velor.feature.login.presentation.ui.welcome

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.login.presentation.ui.component.LegalText
import app.velor.feature.login.presentation.ui.component.LoginLayout
import app.velor.feature.login.presentation.ui.lastaccess.LastAccessState
import app.velor.feature.login.presentation.ui.welcome.viewmodel.WelcomeIntent
import app.velor.feature.login.presentation.ui.welcome.viewmodel.WelcomeIntentReceiver
import app.velor.feature.login.presentation.ui.welcome.viewmodel.WelcomeUiEvent
import app.velor.feature.login.presentation.ui.welcome.viewmodel.WelcomeUiState
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_continue_facebook
import app.velor.feature.login.resources.login_continue_google
import app.velor.feature.login.resources.login_create_account
import app.velor.feature.login.resources.login_dev_server_open
import app.velor.feature.login.resources.login_provider_facebook
import app.velor.feature.login.resources.login_provider_google
import app.velor.feature.login.resources.login_sign_in_button
import app.velor.feature.login.resources.login_social_coming_soon
import app.velor.feature.login.resources.login_terms_privacy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DsRes
import app.velor.core.designsystem.resources.ic_config_filled

private val devServerTouchSize = VelorTheme.sizing.controlXs
private val devServerIconSize = VelorTheme.sizing.iconMd

@Composable
internal fun WelcomeScreen(
    uiState: WelcomeUiState,
    uiEvent: Flow<WelcomeUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<WelcomeIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    lastAccess: LastAccessState = LastAccessState.Sample,
) {
    UiEventsObserver(uiEvent) {
        when (it) {
            is WelcomeUiEvent.NavigateTo -> onNavigate(it.navigationModel)
        }
    }
    LoginLayout(
        lastAccess = lastAccess,
        showPreview = true,
        heroAction = if (uiState.showDevServer) {
            { DevServerButton(onClick = { onExecuteIntent(WelcomeIntent.OpenDevServer) }) }
        } else {
            null
        },
    ) {
        Spacer(modifier = Modifier.weight(1f))
        Button(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(Res.string.login_sign_in_button),
            size = ButtonSize.Large,
            onClick = { onExecuteIntent(WelcomeIntent.OpenSignIn) },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
            SocialButton(
                modifier = Modifier.weight(1f),
                text = stringResource(Res.string.login_provider_google),
                glyph = "G",
                enabled = false,
                compact = true,
                contentDescription = stringResource(Res.string.login_continue_google),
                onClick = {},
            )
            SocialButton(
                modifier = Modifier.weight(1f),
                text = stringResource(Res.string.login_provider_facebook),
                glyph = "f",
                enabled = false,
                compact = true,
                contentDescription = stringResource(Res.string.login_continue_facebook),
                onClick = {},
            )
        }
        Text(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(Res.string.login_social_coming_soon),
            variant = TextVariant.Caption,
            color = VelorTheme.colors.muted,
            textAlign = TextAlign.Center,
        )
        Button(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(Res.string.login_create_account),
            variant = ButtonVariant.Ghost,
            onClick = { onExecuteIntent(WelcomeIntent.OpenSignUp) },
        )
        LegalText(
            modifier = Modifier.fillMaxWidth(),
            template = Res.string.login_terms_privacy,
            textAlign = TextAlign.Center,
        )
    }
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
