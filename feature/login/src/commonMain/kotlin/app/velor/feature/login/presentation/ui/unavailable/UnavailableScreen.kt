package app.velor.feature.login.presentation.ui.unavailable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonSize
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.login.presentation.ui.unavailable.viewmodel.UnavailableIntent
import app.velor.feature.login.presentation.ui.unavailable.viewmodel.UnavailableIntentReceiver
import app.velor.feature.login.presentation.ui.unavailable.viewmodel.UnavailableUiEvent
import app.velor.feature.login.presentation.ui.unavailable.viewmodel.UnavailableUiState
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_unavailable_dev_server
import app.velor.feature.login.resources.login_unavailable_retry
import app.velor.feature.login.resources.login_unavailable_still
import app.velor.feature.login.resources.login_unavailable_text
import app.velor.feature.login.resources.login_unavailable_title
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DsRes
import app.velor.core.designsystem.resources.ic_wifi_off

private val contentMaxWidth = 480.dp
private val iconSize = 48.dp

@Composable
internal fun UnavailableScreen(
    uiState: UnavailableUiState,
    uiEvent: Flow<UnavailableUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<UnavailableIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
) {
    UiEventsObserver(uiEvent) {
        when (it) {
            is UnavailableUiEvent.NavigateTo -> onNavigate(it.navigationModel)
        }
    }
    AppScaffold {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            ContentContainer(maxWidth = contentMaxWidth) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Icon(
                        modifier = Modifier.size(iconSize),
                        painter = painterResource(DsRes.drawable.ic_wifi_off),
                        contentDescription = null,
                        tint = VelorTheme.colors.muted,
                    )
                }
                Text(
                    modifier = Modifier.fillMaxWidth().padding(top = VelorTheme.spacing.semiLarge),
                    text = stringResource(Res.string.login_unavailable_title),
                    variant = TextVariant.Title,
                    textAlign = TextAlign.Center,
                )
                Text(
                    modifier = Modifier.fillMaxWidth().padding(top = VelorTheme.spacing.small),
                    text = stringResource(Res.string.login_unavailable_text),
                    variant = TextVariant.Body,
                    color = VelorTheme.colors.muted,
                    textAlign = TextAlign.Center,
                )
                if (uiState.retryFailed) {
                    Text(
                        modifier = Modifier.fillMaxWidth().padding(top = VelorTheme.spacing.medium),
                        text = stringResource(Res.string.login_unavailable_still),
                        variant = TextVariant.BodySmall,
                        color = VelorTheme.colors.expense,
                        textAlign = TextAlign.Center,
                    )
                }
                Button(
                    modifier = Modifier.fillMaxWidth().padding(top = VelorTheme.spacing.extraLarge),
                    text = stringResource(Res.string.login_unavailable_retry),
                    size = ButtonSize.Large,
                    loading = uiState.isLoading,
                    onClick = { onExecuteIntent(UnavailableIntent.Retry) },
                )
                if (uiState.showDevServer) {
                    Button(
                        modifier = Modifier.fillMaxWidth().padding(top = VelorTheme.spacing.medium),
                        text = stringResource(Res.string.login_unavailable_dev_server),
                        variant = ButtonVariant.Secondary,
                        size = ButtonSize.Large,
                        enabled = !uiState.isLoading,
                        onClick = { onExecuteIntent(UnavailableIntent.OpenDevServer) },
                    )
                }
            }
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        UnavailableScreen(uiState = UnavailableUiState(showDevServer = true, retryFailed = true))
    }
}
