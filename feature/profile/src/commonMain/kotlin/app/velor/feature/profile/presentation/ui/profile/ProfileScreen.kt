package app.velor.feature.profile.presentation.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.list.ListRow
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.BackInterceptor
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.model.auth.AuthProvider
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.profile.presentation.ui.profile.viewmodel.ProfileIntent
import app.velor.feature.profile.presentation.ui.profile.viewmodel.ProfileIntentReceiver
import app.velor.feature.profile.presentation.ui.profile.viewmodel.ProfileSheet
import app.velor.feature.profile.presentation.ui.profile.viewmodel.ProfileUiEvent
import app.velor.feature.profile.presentation.ui.profile.viewmodel.ProfileUiState
import app.velor.feature.profile.resources.Res
import app.velor.feature.profile.resources.profile_change_email
import app.velor.feature.profile.resources.profile_change_name
import app.velor.feature.profile.resources.profile_change_password
import app.velor.feature.profile.resources.profile_delete_account
import app.velor.feature.profile.resources.profile_pending_dismiss
import app.velor.feature.profile.resources.profile_pending_hint
import app.velor.feature.profile.resources.profile_pending_title
import app.velor.feature.profile.resources.profile_provider_facebook
import app.velor.feature.profile.resources.profile_provider_google
import app.velor.feature.profile.resources.profile_provider_other
import app.velor.feature.profile.resources.profile_provider_password
import app.velor.feature.profile.resources.profile_reset_password
import app.velor.feature.profile.resources.profile_signs_in_with
import app.velor.feature.profile.resources.profile_title
import app.velor.feature.profile.resources.profile_unverified
import app.velor.feature.profile.resources.profile_verified
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes

private val contentMaxWidth = VelorTheme.sizing.maxWidthContent

@Composable
internal fun ProfileScreen(
    uiState: ProfileUiState,
    uiEvent: Flow<ProfileUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<ProfileIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    onBack: () -> Unit = {},
) {
    UiEventsObserver(uiEvent) {
        when (it) {
            is ProfileUiEvent.NavigateTo -> onNavigate(it.navigationModel)
        }
    }
    BackInterceptor(enabled = uiState.submitting, onBack = {})
    AppScaffold(
        topBar = {
            ContentContainer(
                maxWidth = contentMaxWidth,
                header = {
                    ScreenHeader(
                        title = stringResource(Res.string.profile_title),
                        compact = true,
                        onBack = if (uiState.submitting) null else onBack,
                    )
                },
            )
        },
    ) {
        ContentContainer(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            maxWidth = contentMaxWidth,
        ) {
            ProfileHeader(uiState)
            uiState.pendingEmail?.let { PendingEmailNotice(email = it, onExecuteIntent = onExecuteIntent) }
            Divider()
            NavigationRow(stringResource(Res.string.profile_change_name)) {
                onExecuteIntent(ProfileIntent.OpenSheet(ProfileSheet.Name))
            }
            if (uiState.hasPassword) {
                NavigationRow(stringResource(Res.string.profile_change_email)) {
                    onExecuteIntent(ProfileIntent.OpenSheet(ProfileSheet.Email))
                }
                NavigationRow(stringResource(Res.string.profile_change_password)) {
                    onExecuteIntent(ProfileIntent.OpenSheet(ProfileSheet.Password))
                }
                NavigationRow(stringResource(Res.string.profile_reset_password)) {
                    onExecuteIntent(ProfileIntent.OpenSheet(ProfileSheet.Reset))
                }
            }
            val providers = uiState.providers.map { stringResource(it.label()) }.joinToString()
            ListRow(
                title = stringResource(Res.string.profile_signs_in_with),
                trailing = {
                    Text(
                        text = providers,
                        variant = TextVariant.Body,
                        color = VelorTheme.colors.muted,
                    )
                },
            )
            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = VelorTheme.spacing.lg, bottom = VelorTheme.spacing.xl),
                text = stringResource(Res.string.profile_delete_account),
                variant = ButtonVariant.Destructive,
                onClick = { onExecuteIntent(ProfileIntent.OpenSheet(ProfileSheet.Delete)) },
            )
        }
    }
    ProfileSheets(uiState = uiState, onExecuteIntent = onExecuteIntent)
}

@Composable
private fun NavigationRow(title: String, onClick: () -> Unit) {
    ListRow(
        title = title,
        onClick = onClick,
        trailing = {
            Icon(
                modifier = Modifier.size(VelorTheme.sizing.iconSm),
                painter = painterResource(DesignSystemRes.drawable.ic_chevron_right),
                contentDescription = null,
                tint = VelorTheme.colors.muted,
            )
        },
    )
}

@Composable
private fun ProfileHeader(uiState: ProfileUiState) {
    val colors = VelorTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = VelorTheme.spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        Box(
            modifier = Modifier.size(VelorTheme.sizing.controlLg).background(colors.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = uiState.displayName.trim().take(1).uppercase(),
                variant = TextVariant.Title,
                color = colors.onPrimary,
            )
        }
        Text(text = uiState.displayName, variant = TextVariant.Headline, textAlign = TextAlign.Center)
        Text(
            text = uiState.email,
            variant = TextVariant.MonoCaption,
            color = colors.muted,
            textAlign = TextAlign.Center,
        )
        if (uiState.loaded) {
            Text(
                text = stringResource(
                    if (uiState.emailVerified) Res.string.profile_verified else Res.string.profile_unverified,
                ),
                variant = TextVariant.Caption,
                color = if (uiState.emailVerified) colors.income else colors.expense,
            )
        }
    }
}

@Composable
private fun PendingEmailNotice(email: String, onExecuteIntent: (Intent<ProfileIntentReceiver>) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = VelorTheme.spacing.md)
            .background(VelorTheme.colors.surface2, RoundedCornerShape(VelorTheme.radius.large))
            .padding(VelorTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
    ) {
        Text(text = stringResource(Res.string.profile_pending_title), variant = TextVariant.BodyMedium)
        Text(text = email, variant = TextVariant.MonoCaption)
        Text(
            text = stringResource(Res.string.profile_pending_hint),
            variant = TextVariant.BodySmall,
            color = VelorTheme.colors.muted,
        )
        Button(
            text = stringResource(Res.string.profile_pending_dismiss),
            variant = ButtonVariant.GhostMuted,
            onClick = { onExecuteIntent(ProfileIntent.DismissPendingEmail) },
        )
    }
}

private fun AuthProvider.label() = when (this) {
    AuthProvider.PASSWORD -> Res.string.profile_provider_password
    AuthProvider.GOOGLE -> Res.string.profile_provider_google
    AuthProvider.FACEBOOK -> Res.string.profile_provider_facebook
    AuthProvider.OTHER -> Res.string.profile_provider_other
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ProfileScreen(
            uiState = ProfileUiState(
                loaded = true,
                displayName = "Ana Souza",
                email = "ana.souza@email.com",
                emailVerified = true,
                providers = listOf(AuthProvider.PASSWORD),
                pendingEmail = "ana@novo.com",
            ),
        )
    }
}
