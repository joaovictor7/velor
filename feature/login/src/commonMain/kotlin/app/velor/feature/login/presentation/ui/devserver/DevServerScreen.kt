package app.velor.feature.login.presentation.ui.devserver

import app.velor.core.designsystem.component.field.Field
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonSize
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.login.presentation.ui.devserver.viewmodel.DevServerIntent
import app.velor.feature.login.presentation.ui.devserver.viewmodel.DevServerIntentReceiver
import app.velor.feature.login.presentation.ui.devserver.viewmodel.DevServerResult
import app.velor.feature.login.presentation.ui.devserver.viewmodel.DevServerUiState
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_dev_server_current
import app.velor.feature.login.resources.login_dev_server_not_configured
import app.velor.feature.login.resources.login_dev_server_restore
import app.velor.feature.login.resources.login_dev_server_result_invalid_url
import app.velor.feature.login.resources.login_dev_server_result_not_allowed
import app.velor.feature.login.resources.login_dev_server_result_not_configured
import app.velor.feature.login.resources.login_dev_server_result_reachable
import app.velor.feature.login.resources.login_dev_server_result_restored
import app.velor.feature.login.resources.login_dev_server_result_saved
import app.velor.feature.login.resources.login_dev_server_result_unhealthy
import app.velor.feature.login.resources.login_dev_server_result_unreachable
import app.velor.feature.login.resources.login_dev_server_save
import app.velor.feature.login.resources.login_dev_server_source_default
import app.velor.feature.login.resources.login_dev_server_source_override
import app.velor.feature.login.resources.login_dev_server_test
import app.velor.feature.login.resources.login_dev_server_title
import app.velor.feature.login.resources.login_dev_server_url_label
import app.velor.feature.login.resources.login_dev_server_url_placeholder
import org.jetbrains.compose.resources.stringResource

private val contentMaxWidth = VelorTheme.sizing.maxWidthContent

@Composable
internal fun DevServerScreen(
    uiState: DevServerUiState,
    onExecuteIntent: (Intent<DevServerIntentReceiver>) -> Unit = {},
    onBack: () -> Unit = {},
) {
    val url = rememberTextFieldState()
    LaunchedEffect(uiState.currentUrl) { url.setTextAndPlaceCursorAtEnd(uiState.currentUrl) }
    AppScaffold(
        topBar = {
            ContentContainer(
                maxWidth = contentMaxWidth,
                header = {
                    ScreenHeader(
                        title = stringResource(Res.string.login_dev_server_title),
                        compact = true,
                        onBack = onBack,
                    )
                },
            )
        },
    ) {
        ContentContainer(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            maxWidth = contentMaxWidth,
        ) {
            Column(
                modifier = Modifier.padding(bottom = VelorTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
                    Text(text = stringResource(Res.string.login_dev_server_current), variant = TextVariant.Kicker)
                    Text(
                        text = uiState.currentUrl.ifEmpty {
                            stringResource(Res.string.login_dev_server_not_configured)
                        },
                        variant = TextVariant.BodyMedium,
                    )
                    Text(
                        text = if (uiState.isOverridden) {
                            stringResource(Res.string.login_dev_server_source_override)
                        } else {
                            stringResource(Res.string.login_dev_server_source_default)
                        },
                        variant = TextVariant.Caption,
                    )
                }
                Field(label = stringResource(Res.string.login_dev_server_url_label)) { fieldModifier ->
                    TextField(
                        modifier = Modifier.fillMaxWidth().then(fieldModifier),
                        state = url,
                        placeholderText = stringResource(Res.string.login_dev_server_url_placeholder),
                        enabled = !uiState.isBusy,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                    )
                }
                uiState.result?.let { result ->
                    Text(
                        text = result.message(),
                        variant = TextVariant.BodySmall,
                        color = if (result.isSuccess) VelorTheme.colors.income else VelorTheme.colors.expense,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
                    Button(
                        modifier = Modifier.weight(1f),
                        text = stringResource(Res.string.login_dev_server_test),
                        variant = ButtonVariant.Secondary,
                        size = ButtonSize.Large,
                        enabled = !uiState.isBusy,
                        onClick = { onExecuteIntent(DevServerIntent.Test(url.text.toString())) },
                    )
                    Button(
                        modifier = Modifier.weight(1f),
                        text = stringResource(Res.string.login_dev_server_save),
                        size = ButtonSize.Large,
                        enabled = !uiState.isBusy,
                        loading = uiState.isBusy,
                        onClick = { onExecuteIntent(DevServerIntent.Save(url.text.toString())) },
                    )
                }
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    text = stringResource(Res.string.login_dev_server_restore),
                    variant = ButtonVariant.Ghost,
                    enabled = uiState.isOverridden && !uiState.isBusy,
                    onClick = { onExecuteIntent(DevServerIntent.RestoreDefault) },
                )
            }
        }
    }
}

@Composable
private fun DevServerResult.message(): String = when (this) {
    is DevServerResult.Reachable -> stringResource(Res.string.login_dev_server_result_reachable)
    is DevServerResult.Unhealthy -> stringResource(Res.string.login_dev_server_result_unhealthy, httpStatus)
    is DevServerResult.Unreachable -> stringResource(Res.string.login_dev_server_result_unreachable)
    is DevServerResult.InvalidUrl -> stringResource(Res.string.login_dev_server_result_invalid_url)
    is DevServerResult.NotConfigured -> stringResource(Res.string.login_dev_server_result_not_configured)
    is DevServerResult.NotAllowed -> stringResource(Res.string.login_dev_server_result_not_allowed)
    is DevServerResult.Saved -> stringResource(Res.string.login_dev_server_result_saved)
    is DevServerResult.Restored -> stringResource(Res.string.login_dev_server_result_restored)
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        DevServerScreen(
            uiState = DevServerUiState(
                currentUrl = "http://10.0.2.2:8080",
                isOverridden = true,
                result = DevServerResult.Reachable,
            ),
        )
    }
}
