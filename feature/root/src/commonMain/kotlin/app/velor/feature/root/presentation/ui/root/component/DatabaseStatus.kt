package app.velor.feature.root.presentation.ui.root.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonSize
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.feature.root.resources.Res
import app.velor.feature.root.resources.root_database_opening
import app.velor.core.ui.resources.sign_out
import org.jetbrains.compose.resources.stringResource
import app.velor.core.ui.resources.Res as UiRes

private val contentMaxWidth = VelorTheme.sizing.maxWidthContent

@Composable
internal fun DatabaseOpening() {
    AppScaffold {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
            ) {
                CircularProgressIndicator(color = VelorTheme.colors.primary)
                Text(text = stringResource(Res.string.root_database_opening), variant = TextVariant.BodySmall)
            }
        }
    }
}

@Composable
internal fun DatabaseProblem(
    title: String,
    text: String,
    actionLabel: String,
    onAction: () -> Unit,
    signingOut: Boolean,
    onSignOut: () -> Unit,
) {
    AppScaffold {
        Box(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center,
        ) {
            ContentContainer(maxWidth = contentMaxWidth) {
                EmptyState(
                    title = title,
                    text = text,
                    action = {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = VelorTheme.spacing.md),
                            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                        ) {
                            Button(
                                modifier = Modifier.fillMaxWidth(),
                                text = actionLabel,
                                size = ButtonSize.Large,
                                enabled = !signingOut,
                                onClick = onAction,
                            )
                            Button(
                                modifier = Modifier.fillMaxWidth(),
                                text = stringResource(UiRes.string.sign_out),
                                variant = ButtonVariant.Ghost,
                                size = ButtonSize.Large,
                                enabled = !signingOut,
                                loading = signingOut,
                                onClick = onSignOut,
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        DatabaseProblem(
            title = "Could not open your data",
            text = "It may pass. Try again.",
            actionLabel = "Try again",
            onAction = { },
            signingOut = false,
            onSignOut = { },
        )
    }
}
