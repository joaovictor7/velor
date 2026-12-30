package app.velor.feature.settings.presentation.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.currency.CurrencyList
import app.velor.core.designsystem.component.currency.currencyName
import app.velor.core.designsystem.component.dialog.ActionsDialog
import app.velor.core.designsystem.component.dialog.ConfirmDialog
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.icontile.IconTile
import app.velor.core.designsystem.component.list.ListRow
import app.velor.core.designsystem.component.list.SwitchRow
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.designsystem.component.segmented.SegmentedControl
import app.velor.core.designsystem.component.segmented.SegmentedOption
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.ic_appearance
import app.velor.core.designsystem.resources.ic_bedtime
import app.velor.core.designsystem.resources.ic_bell
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.resources.ic_config_filled
import app.velor.core.designsystem.resources.ic_info
import app.velor.core.designsystem.resources.ic_money
import app.velor.core.designsystem.resources.ic_monitor
import app.velor.core.designsystem.resources.ic_sign_out
import app.velor.core.designsystem.resources.ic_sync_cloud
import app.velor.core.designsystem.resources.ic_sunny
import app.velor.core.designsystem.resources.ic_visibility_off
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.enums.Theme
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.model.SettingsEntry
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.settings.presentation.component.isAlert
import app.velor.feature.settings.presentation.component.syncRowSubtitle
import app.velor.feature.settings.presentation.model.SignOutBlock
import app.velor.feature.settings.presentation.model.SignOutError
import app.velor.feature.settings.presentation.ui.settings.viewmodel.SettingsIntent
import app.velor.feature.settings.presentation.ui.settings.viewmodel.SettingsIntentReceiver
import app.velor.feature.settings.presentation.ui.settings.viewmodel.SettingsUiEvent
import app.velor.feature.settings.presentation.ui.settings.viewmodel.SettingsUiState
import app.velor.feature.settings.resources.Res
import app.velor.feature.settings.resources.settings_appearance
import app.velor.feature.settings.resources.settings_appearance_dark
import app.velor.feature.settings.resources.settings_appearance_light
import app.velor.feature.settings.resources.settings_appearance_system
import app.velor.feature.settings.resources.settings_dev_server
import app.velor.feature.settings.resources.settings_notifications_title
import app.velor.feature.settings.resources.settings_principal_currency
import app.velor.feature.settings.resources.settings_principal_currency_sheet_title
import app.velor.feature.settings.resources.settings_privacy_title
import app.velor.feature.settings.resources.settings_sign_out_confirm
import app.velor.feature.settings.resources.settings_sign_out_text
import app.velor.feature.settings.resources.settings_sign_out_text_web
import app.velor.feature.settings.resources.logout_anyway
import app.velor.feature.settings.resources.logout_pending_email
import app.velor.feature.settings.resources.logout_pending_offline
import app.velor.feature.settings.resources.logout_pending_text
import app.velor.feature.settings.resources.logout_pending_text_web
import app.velor.feature.settings.resources.logout_pending_title
import app.velor.feature.settings.resources.logout_refused_text_web
import app.velor.feature.settings.resources.logout_sync_and_exit
import app.velor.feature.settings.resources.settings_sign_out_title
import app.velor.feature.settings.resources.sync_error_invalid_items
import app.velor.feature.settings.resources.sync_error_invalid_items_web
import app.velor.feature.settings.resources.sync_error_rate_limited
import app.velor.feature.settings.resources.sync_error_server
import app.velor.feature.settings.resources.sync_error_session
import app.velor.feature.settings.resources.sync_update_text
import app.velor.feature.settings.resources.sync_update_text_web
import app.velor.feature.settings.resources.settings_version
import app.velor.feature.settings.resources.sync_title
import app.velor.feature.settings.resources.settings_version_value
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.ui.resources.cancel
import app.velor.core.ui.resources.settings
import app.velor.core.ui.resources.sign_out
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.ui.resources.Res as UiRes

private val themeOrder = listOf(Theme.AUTO, Theme.LIGHT, Theme.DARK)
private val themeIcons = listOf(
    DesignSystemRes.drawable.ic_monitor,
    DesignSystemRes.drawable.ic_sunny,
    DesignSystemRes.drawable.ic_bedtime,
)
private val themeControlWidth = VelorTheme.sizing.controlMd * themeOrder.size + VelorTheme.spacing.sm
private val rowMinHeight = VelorTheme.sizing.controlLg

@Composable
internal fun SettingsScreen(
    uiState: SettingsUiState,
    uiEvent: Flow<SettingsUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<SettingsIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    onBack: () -> Unit = {},
) {
    UiEventsObserver(uiEvent) {
        when (it) {
            is SettingsUiEvent.NavigateTo -> onNavigate(it.navigationModel)
        }
    }
    AppScaffold(
        topBar = {
            ContentContainer(
                maxWidth = VelorTheme.sizing.maxWidthContent,
                header = {
                    ScreenHeader(
                        title = stringResource(UiRes.string.settings),
                        compact = true,
                        onBack = onBack,
                    )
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
            Divider()
            EntryRows(uiState.entriesBeforePreferences, onExecuteIntent)
            if (uiState.preferencesLoaded) {
                SwitchRow(
                    title = stringResource(Res.string.settings_privacy_title),
                    icon = DesignSystemRes.drawable.ic_visibility_off,
                    checked = uiState.hideValues,
                    onCheckedChange = { onExecuteIntent(SettingsIntent.SetHideValues(it)) },
                )
                AppearanceRow(
                    theme = uiState.theme,
                    onSelect = { onExecuteIntent(SettingsIntent.SetTheme(it)) },
                )
            }
            if (uiState.principalCurrency != null) {
                ListRow(
                    title = stringResource(Res.string.settings_principal_currency),
                    icon = DesignSystemRes.drawable.ic_money,
                    onClick = { onExecuteIntent(SettingsIntent.SetCurrencySheetVisible(true)) },
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                        ) {
                            val currencyDescription = currencyName(uiState.principalCurrency)
                            Text(
                                modifier = Modifier.semantics { contentDescription = currencyDescription },
                                text = uiState.principalCurrency.uppercase(),
                                variant = TextVariant.MonoCaption,
                                color = VelorTheme.colors.muted,
                            )
                            Icon(
                                modifier = Modifier.size(VelorTheme.sizing.iconSm),
                                painter = painterResource(DesignSystemRes.drawable.ic_chevron_right),
                                contentDescription = null,
                                tint = VelorTheme.colors.muted,
                            )
                        }
                    },
                )
            }
            uiState.sync?.let { sync ->
                ListRow(
                    title = stringResource(Res.string.sync_title),
                    subtitle = syncRowSubtitle(sync),
                    subtitleColor = if (sync.isAlert) VelorTheme.colors.expense else Color.Unspecified,
                    icon = DesignSystemRes.drawable.ic_sync_cloud,
                    attention = sync.attention,
                    onClick = { onExecuteIntent(SettingsIntent.OpenSync) },
                    trailing = { Chevron() },
                )
            }
            if (uiState.alertsSupported) {
                ListRow(
                    title = stringResource(Res.string.settings_notifications_title),
                    icon = DesignSystemRes.drawable.ic_bell,
                    onClick = { onExecuteIntent(SettingsIntent.OpenNotifications) },
                    trailing = { Chevron() },
                )
            }
            EntryRows(uiState.entriesAfterPreferences, onExecuteIntent)
            if (uiState.showDevServer) {
                ListRow(
                    title = stringResource(Res.string.settings_dev_server),
                    icon = DesignSystemRes.drawable.ic_config_filled,
                    onClick = { onExecuteIntent(SettingsIntent.OpenDevServer) },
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
            ListRow(
                title = stringResource(Res.string.settings_version),
                icon = DesignSystemRes.drawable.ic_info,
                trailing = {
                    val version = stringResource(
                        Res.string.settings_version_value,
                        uiState.versionName,
                        uiState.versionCode,
                    )
                    Text(
                        text = version,
                        variant = TextVariant.MonoCaption,
                        color = VelorTheme.colors.muted,
                    )
                },
            )
            ListRow(
                title = stringResource(UiRes.string.sign_out),
                icon = DesignSystemRes.drawable.ic_sign_out,
                onClick = if (uiState.isSigningOut) null else {
                    { onExecuteIntent(SettingsIntent.RequestSignOut) }
                },
                trailing = if (uiState.isSigningOut) {
                    {
                        CircularProgressIndicator(
                            modifier = Modifier.size(VelorTheme.sizing.iconSm),
                            strokeWidth = VelorTheme.stroke.regular,
                            color = VelorTheme.colors.primary,
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
    if (uiState.currencySheetVisible) {
        AdaptiveSheet(
            title = stringResource(Res.string.settings_principal_currency_sheet_title),
            onDismiss = { onExecuteIntent(SettingsIntent.SetCurrencySheetVisible(false)) },
        ) {
            CurrencyList(
                selected = uiState.principalCurrency,
                onSelect = { onExecuteIntent(SettingsIntent.SelectPrincipalCurrency(it)) },
            )
        }
    }
    uiState.signOutPrompt?.let { prompt ->
        val reason = when (prompt.block) {
            SignOutBlock.Offline -> stringResource(Res.string.logout_pending_offline)
            SignOutBlock.EmailNotVerified -> stringResource(Res.string.logout_pending_email)
            null -> null
        }
        ActionsDialog(
            title = stringResource(Res.string.logout_pending_title),
            text = listOfNotNull(
                pluralStringResource(
                    when {
                        prompt.refusedOnly -> Res.plurals.logout_refused_text_web
                        uiState.dataOnDevice -> Res.plurals.logout_pending_text
                        else -> Res.plurals.logout_pending_text_web
                    },
                    prompt.pending,
                    prompt.pending,
                ),
                reason,
            ).joinToString(" "),
            primaryLabel = stringResource(Res.string.logout_sync_and_exit)
                .takeIf { prompt.block == null && !prompt.refusedOnly },
            dangerLabel = stringResource(Res.string.logout_anyway),
            dismissLabel = stringResource(UiRes.string.cancel),
            error = prompt.error?.let { signOutErrorText(it, uiState.dataOnDevice) },
            busy = prompt.syncing,
            onPrimary = { onExecuteIntent(SettingsIntent.SyncAndSignOut) },
            onDanger = { onExecuteIntent(SettingsIntent.SignOutAnyway) },
            onDismiss = { onExecuteIntent(SettingsIntent.DismissSignOut) },
        )
    }
    if (uiState.signOutConfirmVisible) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_sign_out_title),
            text = stringResource(
                if (uiState.dataOnDevice) {
                    Res.string.settings_sign_out_text
                } else {
                    Res.string.settings_sign_out_text_web
                },
            ),
            confirmLabel = stringResource(Res.string.settings_sign_out_confirm),
            dismissLabel = stringResource(UiRes.string.cancel),
            destructive = true,
            onConfirm = { onExecuteIntent(SettingsIntent.ConfirmSignOut) },
            onDismiss = { onExecuteIntent(SettingsIntent.DismissSignOut) },
        )
    }
}

@Composable
private fun EntryRows(entries: List<SettingsEntry>, onExecuteIntent: (Intent<SettingsIntentReceiver>) -> Unit) {
    entries.forEach { entry ->
        ListRow(
            title = stringResource(entry.title),
            icon = entry.icon,
            onClick = { onExecuteIntent(SettingsIntent.OpenEntry(entry.navKey)) },
            trailing = { Chevron() },
        )
    }
}

@Composable
private fun Chevron() {
    Icon(
        modifier = Modifier.size(VelorTheme.sizing.iconSm),
        painter = painterResource(DesignSystemRes.drawable.ic_chevron_right),
        contentDescription = null,
        tint = VelorTheme.colors.muted,
    )
}

@Composable
private fun AppearanceRow(theme: Theme, onSelect: (Theme) -> Unit) {
    val labels = listOf(
        stringResource(Res.string.settings_appearance_system),
        stringResource(Res.string.settings_appearance_light),
        stringResource(Res.string.settings_appearance_dark),
    )
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = rowMinHeight)
            .padding(vertical = VelorTheme.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            IconTile(icon = DesignSystemRes.drawable.ic_appearance)
            Text(text = stringResource(Res.string.settings_appearance), variant = TextVariant.BodyMedium)
        }
        SegmentedControl(
            modifier = Modifier.width(themeControlWidth),
            options = labels.mapIndexed { index, label ->
                SegmentedOption(icon = themeIcons[index], description = label)
            },
            selectedIndex = themeOrder.indexOf(theme),
            onSelect = { onSelect(themeOrder[it]) },
        )
    }
    Divider()
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        SettingsScreen(
            uiState = SettingsUiState(
                preferencesLoaded = true,
                hideValues = true,
                versionName = "1.0.0",
                versionCode = 1,
                showDevServer = true,
            ),
        )
    }
}

@Composable
private fun signOutErrorText(error: SignOutError, dataOnDevice: Boolean): String = stringResource(
    when (error) {
        SignOutError.UpdateRequired ->
            if (dataOnDevice) Res.string.sync_update_text else Res.string.sync_update_text_web
        SignOutError.RateLimited -> Res.string.sync_error_rate_limited
        SignOutError.Session -> Res.string.sync_error_session
        SignOutError.InvalidItems ->
            if (dataOnDevice) Res.string.sync_error_invalid_items else Res.string.sync_error_invalid_items_web
        SignOutError.Server -> Res.string.sync_error_server
    },
)
