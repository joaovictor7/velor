package app.velor.feature.login.presentation.ui.consent

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonSize
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.domain.model.consent.ConsentDocument
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.login.presentation.ui.component.LoginLayout
import app.velor.feature.login.presentation.ui.consent.viewmodel.ConsentDocumentRow
import app.velor.feature.login.presentation.ui.consent.viewmodel.ConsentIntent
import app.velor.feature.login.presentation.ui.consent.viewmodel.ConsentIntentReceiver
import app.velor.feature.login.presentation.ui.consent.viewmodel.ConsentUiState
import app.velor.feature.login.presentation.ui.lastaccess.LastAccessState
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_consent_accept
import app.velor.feature.login.resources.login_consent_cancel
import app.velor.feature.login.resources.login_consent_title
import app.velor.feature.login.resources.login_privacy_link
import app.velor.feature.login.resources.login_terms_link
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DsRes
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.resources.ic_google

private val glyphSize = VelorTheme.sizing.controlSm
private val rowMinHeight = VelorTheme.sizing.controlLg
private val chevronSize = VelorTheme.sizing.iconSm
private val logoSize = VelorTheme.sizing.iconMd

@Composable
internal fun ConsentScreen(
    uiState: ConsentUiState,
    onExecuteIntent: (Intent<ConsentIntentReceiver>) -> Unit = {},
    lastAccess: LastAccessState = LastAccessState.Sample,
) {
    LoginLayout(
        title = stringResource(Res.string.login_consent_title),
        lastAccess = lastAccess,
    ) {
        Identity(uiState = uiState)
        Documents(documents = uiState.documents)
        Spacer(modifier = Modifier.weight(1f))
        Button(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(Res.string.login_consent_accept),
            size = ButtonSize.Large,
            enabled = !uiState.isBusy || uiState.isAccepting,
            loading = uiState.isAccepting,
            onClick = { onExecuteIntent(ConsentIntent.Accept) },
        )
        Button(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(Res.string.login_consent_cancel),
            variant = ButtonVariant.GhostMuted,
            enabled = !uiState.isBusy,
            onClick = { onExecuteIntent(ConsentIntent.Cancel) },
        )
    }
}

@Composable
private fun Identity(uiState: ConsentUiState) {
    val colors = VelorTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = VelorTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        Box(
            modifier = Modifier
                .size(glyphSize)
                .then(
                    if (uiState.isGoogle) {
                        Modifier.border(VelorTheme.stroke.hairline, colors.line, CircleShape)
                    } else {
                        Modifier.background(colors.surface2, CircleShape)
                    }
                )
                .clearAndSetSemantics { },
            contentAlignment = Alignment.Center,
        ) {
            if (uiState.isGoogle) {
                Image(
                    modifier = Modifier.size(logoSize),
                    painter = painterResource(DsRes.drawable.ic_google),
                    contentDescription = null,
                )
            } else {
                Text(text = uiState.initial, variant = TextVariant.BodyMedium, color = colors.accent)
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
            Text(text = uiState.name, variant = TextVariant.BodyMedium)
            if (uiState.email.isNotEmpty() && uiState.email != uiState.name) {
                Text(text = uiState.email, variant = TextVariant.MonoCaption, color = colors.muted)
            }
        }
    }
}

@Composable
private fun Documents(documents: List<ConsentDocumentRow>) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface, shape)
            .border(VelorTheme.stroke.hairline, colors.line, shape),
    ) {
        documents.forEachIndexed { index, row ->
            if (index > 0) Divider()
            DocumentRow(row = row)
        }
    }
}

@Composable
private fun DocumentRow(row: ConsentDocumentRow) {
    val uriHandler = LocalUriHandler.current
    val url = row.url
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (url != null) Modifier.clickable(role = Role.Button) { uriHandler.openUri(url) } else Modifier)
            .defaultMinSize(minHeight = rowMinHeight)
            .padding(horizontal = VelorTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(
                when (row.document) {
                    ConsentDocument.TERMS -> Res.string.login_terms_link
                    ConsentDocument.PRIVACY -> Res.string.login_privacy_link
                }
            ),
            variant = TextVariant.BodyMedium,
        )
        if (url != null) {
            Icon(
                modifier = Modifier.size(chevronSize),
                painter = painterResource(DsRes.drawable.ic_chevron_right),
                contentDescription = null,
                tint = VelorTheme.colors.muted,
            )
        }
    }
}

private val previewState = ConsentUiState(
    initial = "A",
    isGoogle = true,
    name = "Ana Souza",
    email = "ana@email.com",
    documents = listOf(
        ConsentDocumentRow(ConsentDocument.TERMS, "https://velor.app/terms"),
        ConsentDocumentRow(ConsentDocument.PRIVACY, null),
    ),
)

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ConsentScreen(uiState = previewState)
    }
}

@Composable
@Preview(widthDp = 1280, heightDp = 800)
private fun PreviewWide() {
    VelorTheme {
        CompositionLocalProvider(LocalWindowWidthClass provides WindowWidthClass.Expanded) {
            ConsentScreen(uiState = previewState.copy(isAccepting = true))
        }
    }
}
