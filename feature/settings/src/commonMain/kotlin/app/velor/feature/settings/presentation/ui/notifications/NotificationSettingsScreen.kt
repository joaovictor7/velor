package app.velor.feature.settings.presentation.ui.notifications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.velor.core.designsystem.component.card.NotificationsOffCard
import app.velor.core.designsystem.component.choice.ChoiceRow
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.list.ListRow
import app.velor.core.designsystem.component.list.SwitchRow
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.designsystem.component.skeleton.ListRowSkeleton
import app.velor.core.designsystem.component.skeleton.Skeleton
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.designsystem.resources.ic_alert
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.resources.ic_clock
import app.velor.core.designsystem.resources.ic_flow_income
import app.velor.core.designsystem.resources.ic_invoice
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.AlertPreferences
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.notification.NotificationPermissionStatus
import app.velor.core.ui.notification.rememberNotificationPermission
import app.velor.feature.settings.presentation.ui.notifications.viewmodel.NotificationSettingsIntent
import app.velor.feature.settings.presentation.ui.notifications.viewmodel.NotificationSettingsIntentReceiver
import app.velor.feature.settings.presentation.ui.notifications.viewmodel.NotificationSettingsUiState
import app.velor.feature.settings.resources.Res
import app.velor.feature.settings.resources.settings_notifications_hour
import app.velor.feature.settings.resources.settings_notifications_income
import app.velor.feature.settings.resources.settings_notifications_income_hint
import app.velor.feature.settings.resources.settings_notifications_overdue
import app.velor.feature.settings.resources.settings_notifications_overdue_hint
import app.velor.feature.settings.resources.settings_notifications_statement
import app.velor.feature.settings.resources.settings_notifications_statement_hint
import app.velor.feature.settings.resources.settings_notifications_title
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val HOURS_ABOVE_SELECTED = 3

@Composable
internal fun NotificationSettingsScreen(
    uiState: NotificationSettingsUiState,
    onExecuteIntent: (Intent<NotificationSettingsIntentReceiver>) -> Unit = {},
    onBack: () -> Unit = {},
) {
    val permission = rememberNotificationPermission()
    AppScaffold(
        topBar = {
            ContentContainer(
                maxWidth = VelorTheme.sizing.maxWidthContent,
                header = {
                    ScreenHeader(
                        title = stringResource(Res.string.settings_notifications_title),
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
            Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
                if (permission.status == NotificationPermissionStatus.DENIED ||
                    permission.status == NotificationPermissionStatus.NOT_REQUESTED
                ) {
                    NotificationsOffCard(onTurnOn = { permission.request() })
                }
                val preferences = uiState.preferences
                if (preferences == null) {
                    NotificationSettingsSkeleton()
                } else {
                    PreferenceRows(preferences, uiState.anyTypeEnabled, onExecuteIntent)
                }
            }
        }
    }
    val selectedHour = uiState.preferences?.hour
    if (uiState.hourSheetVisible && selectedHour != null) {
        HourSheet(selected = selectedHour, onExecuteIntent = onExecuteIntent)
    }
}

@Composable
private fun PreferenceRows(
    preferences: AlertPreferences,
    hourEnabled: Boolean,
    onExecuteIntent: (Intent<NotificationSettingsIntentReceiver>) -> Unit,
) {
    Column {
        AlertType.entries.forEach { type ->
            SwitchRow(
                title = stringResource(
                    when (type) {
                        AlertType.OVERDUE_PAYMENT -> Res.string.settings_notifications_overdue
                        AlertType.EXPECTED_INCOME -> Res.string.settings_notifications_income
                        AlertType.STATEMENT_CLOSING -> Res.string.settings_notifications_statement
                    },
                ),
                subtitle = stringResource(
                    when (type) {
                        AlertType.OVERDUE_PAYMENT -> Res.string.settings_notifications_overdue_hint
                        AlertType.EXPECTED_INCOME -> Res.string.settings_notifications_income_hint
                        AlertType.STATEMENT_CLOSING -> Res.string.settings_notifications_statement_hint
                    },
                ),
                icon = when (type) {
                    AlertType.OVERDUE_PAYMENT -> DesignSystemRes.drawable.ic_alert
                    AlertType.EXPECTED_INCOME -> DesignSystemRes.drawable.ic_flow_income
                    AlertType.STATEMENT_CLOSING -> DesignSystemRes.drawable.ic_invoice
                },
                checked = preferences.isEnabled(type),
                onCheckedChange = { onExecuteIntent(NotificationSettingsIntent.SetTypeEnabled(type, it)) },
            )
        }
        ListRow(
            title = stringResource(Res.string.settings_notifications_hour),
            icon = DesignSystemRes.drawable.ic_clock,
            enabled = hourEnabled,
            onClick = { onExecuteIntent(NotificationSettingsIntent.SetHourSheetVisible(true)) },
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                ) {
                    Text(
                        text = hourText(preferences.hour),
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
}

@Composable
private fun HourSheet(selected: Int, onExecuteIntent: (Intent<NotificationSettingsIntentReceiver>) -> Unit) {
    AdaptiveSheet(
        title = stringResource(Res.string.settings_notifications_hour),
        onDismiss = { onExecuteIntent(NotificationSettingsIntent.SetHourSheetVisible(false)) },
        scrollable = false,
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f, fill = false).selectableGroup(),
            state = rememberLazyListState((selected - HOURS_ABOVE_SELECTED).coerceAtLeast(0)),
        ) {
            items(AlertPreferences.HOURS.toList()) { hour ->
                ChoiceRow(
                    title = hourText(hour),
                    selected = hour == selected,
                    titleVariant = TextVariant.AmountSmall,
                    onClick = { onExecuteIntent(NotificationSettingsIntent.SelectHour(hour)) },
                )
            }
        }
    }
}

private fun hourText(hour: Int) = "${hour.toString().padStart(2, '0')}:00"

@Composable
private fun NotificationSettingsSkeleton() {
    Skeleton(
        loading = true,
        placeholder = {
            Column {
                repeat(AlertType.entries.size + 1) { ListRowSkeleton(index = it) }
            }
        },
        content = {},
    )
}
