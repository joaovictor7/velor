package app.velor.feature.settings.presentation.ui.sync

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.info.InfoRow
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalReduceMotion
import app.velor.core.designsystem.resources.ic_alert
import app.velor.core.designsystem.resources.ic_mail
import app.velor.core.designsystem.resources.ic_sync_cloud_done
import app.velor.core.designsystem.resources.ic_sync_cloud_off
import app.velor.core.designsystem.resources.ic_sync_cloud_pending
import app.velor.core.designsystem.resources.ic_sync_running
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.sync.PendingByType
import app.velor.core.domain.finance.sync.SyncPhase
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.settings.presentation.component.lastSyncText
import app.velor.feature.settings.presentation.component.syncText
import app.velor.feature.settings.presentation.component.syncTitle
import app.velor.feature.settings.presentation.model.LastSync
import app.velor.feature.settings.presentation.model.PendingItem
import app.velor.feature.settings.presentation.model.PendingKind
import app.velor.feature.settings.presentation.model.SyncStatusUi
import app.velor.feature.settings.presentation.ui.sync.viewmodel.SyncIntent
import app.velor.feature.settings.presentation.ui.sync.viewmodel.SyncIntentReceiver
import app.velor.feature.settings.presentation.ui.sync.viewmodel.SyncUiEvent
import app.velor.feature.settings.presentation.ui.sync.viewmodel.SyncUiState
import app.velor.feature.settings.resources.Res
import app.velor.feature.settings.resources.sync_confirm_email
import app.velor.feature.settings.resources.sync_footer
import app.velor.feature.settings.resources.sync_footer_web
import app.velor.feature.settings.resources.sync_last
import app.velor.feature.settings.resources.sync_never_value
import app.velor.feature.settings.resources.sync_nothing
import app.velor.feature.settings.resources.sync_pending_accounts
import app.velor.feature.settings.resources.sync_pending_categories
import app.velor.feature.settings.resources.sync_pending_entries
import app.velor.feature.settings.resources.sync_now
import app.velor.feature.settings.resources.sync_row_running
import app.velor.feature.settings.resources.sync_title
import app.velor.feature.settings.resources.sync_to_send
import app.velor.feature.settings.resources.sync_to_send_count
import kotlinx.datetime.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes

private const val PENDING_SEPARATOR = " · "
private const val SPIN_MILLIS = 1000
private const val FULL_TURN = 360f

@Composable
internal fun SyncScreen(
    uiState: SyncUiState,
    uiEvent: Flow<SyncUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<SyncIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    onBack: () -> Unit = {},
) {
    UiEventsObserver(uiEvent) {
        when (it) {
            is SyncUiEvent.NavigateTo -> onNavigate(it.navigationModel)
        }
    }
    AppScaffold(
        topBar = {
            ContentContainer(
                maxWidth = VelorTheme.sizing.maxWidthContent,
                header = {
                    ScreenHeader(title = stringResource(Res.string.sync_title), compact = true, onBack = onBack)
                },
            )
        },
    ) {
        ContentContainer(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = VelorTheme.spacing.md),
            maxWidth = VelorTheme.sizing.maxWidthContent,
        ) {
            val status = uiState.status ?: return@ContentContainer
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.lg),
            ) {
                StatusBlock(status, uiState.dataOnDevice)
                Column {
                    InfoRow(
                        label = stringResource(Res.string.sync_last),
                        value = status.lastSync?.let { lastSyncText(it).replaceFirstChar(Char::uppercase) }
                            ?: stringResource(Res.string.sync_never_value),
                    )
                    val breakdown = status.pendingItems.map { pendingText(it) }.joinToString(PENDING_SEPARATOR)
                    InfoRow(
                        label = stringResource(Res.string.sync_to_send),
                        value = if (status.sendable > 0) {
                            pluralStringResource(Res.plurals.sync_to_send_count, status.sendable, status.sendable)
                        } else {
                            stringResource(Res.string.sync_nothing)
                        },
                        extra = breakdown.takeIf { it.isNotEmpty() }?.let { text ->
                            { Text(text = text, variant = TextVariant.Caption, color = VelorTheme.colors.muted) }
                        },
                    )
                }
                Button(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (status.phase == SyncPhase.Offline) VelorTheme.opacity.disabled else 1f),
                    text = when (status.phase) {
                        SyncPhase.EmailNotVerified -> stringResource(Res.string.sync_confirm_email)
                        SyncPhase.Running -> stringResource(Res.string.sync_row_running)
                        else -> stringResource(Res.string.sync_now)
                    },
                    enabled = status.phase != SyncPhase.Running,
                    onClick = { onExecuteIntent(SyncIntent.SyncNow) },
                )
                Text(
                    modifier = Modifier.fillMaxWidth(),
                    text = stringResource(
                        if (uiState.dataOnDevice) Res.string.sync_footer else Res.string.sync_footer_web,
                    ),
                    variant = TextVariant.Caption,
                    color = VelorTheme.colors.muted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun pendingText(item: PendingItem): String = when (item.kind) {
    PendingKind.Entries -> pluralStringResource(Res.plurals.sync_pending_entries, item.count, item.count)
    PendingKind.Accounts -> pluralStringResource(Res.plurals.sync_pending_accounts, item.count, item.count)
    PendingKind.Categories -> pluralStringResource(Res.plurals.sync_pending_categories, item.count, item.count)
}

@Composable
private fun StatusBlock(status: SyncStatusUi, dataOnDevice: Boolean) {
    val colors = VelorTheme.colors
    val (icon, tint, background) = when (status.phase) {
        SyncPhase.Synced -> Triple(DesignSystemRes.drawable.ic_sync_cloud_done, colors.income, colors.successSoft)
        SyncPhase.Pending -> Triple(DesignSystemRes.drawable.ic_sync_cloud_pending, colors.ink, colors.surface2)
        SyncPhase.Running -> Triple(DesignSystemRes.drawable.ic_sync_running, colors.ink, colors.surface2)
        SyncPhase.Offline -> Triple(DesignSystemRes.drawable.ic_sync_cloud_off, colors.muted, colors.surface2)
        SyncPhase.Failed, SyncPhase.UpdateRequired ->
            Triple(DesignSystemRes.drawable.ic_alert, colors.expense, colors.dangerSoft)
        SyncPhase.EmailNotVerified -> Triple(DesignSystemRes.drawable.ic_mail, colors.warning, colors.warningSoft)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        StatusIcon(icon = icon, tint = tint, background = background, spinning = status.phase == SyncPhase.Running)
        Text(text = syncTitle(status), variant = TextVariant.Title, textAlign = TextAlign.Center)
        Text(
            text = syncText(status, dataOnDevice),
            variant = TextVariant.BodySmall,
            color = colors.muted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun StatusIcon(icon: DrawableResource, tint: Color, background: Color, spinning: Boolean) {
    val rotation = if (spinning && !LocalReduceMotion.current) {
        val transition = rememberInfiniteTransition()
        val angle by transition.animateFloat(
            initialValue = 0f,
            targetValue = FULL_TURN,
            animationSpec = infiniteRepeatable(tween(SPIN_MILLIS, easing = LinearEasing), RepeatMode.Restart),
        )
        angle
    } else {
        0f
    }
    Box(
        modifier = Modifier.size(VelorTheme.sizing.statusIcon).background(background, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            modifier = Modifier.size(VelorTheme.sizing.iconXl).rotate(rotation),
            painter = painterResource(icon),
            contentDescription = null,
            tint = tint,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        SyncScreen(
            uiState = SyncUiState(
                status = SyncStatusUi(
                    phase = SyncPhase.Pending,
                    failure = null,
                    sendable = 3,
                    lastSync = LastSync(LocalDate(2026, 12, 20), 14, 32, today = true),
                    attention = false,
                    byType = PendingByType(entries = 3, accounts = 1, categories = 1),
                ),
            ),
        )
    }
}
