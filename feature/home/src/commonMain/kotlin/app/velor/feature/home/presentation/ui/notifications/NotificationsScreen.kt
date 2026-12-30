package app.velor.feature.home.presentation.ui.notifications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.velor.core.designsystem.component.card.NotificationsOffCard
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.empty.ErrorState
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.list.ListRow
import app.velor.core.designsystem.component.list.SectionHeader
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.skeleton.ListRowSkeleton
import app.velor.core.designsystem.component.skeleton.SectionHeaderSkeleton
import app.velor.core.designsystem.component.skeleton.Skeleton
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.designsystem.resources.ic_alert
import app.velor.core.designsystem.resources.ic_check
import app.velor.core.designsystem.resources.ic_flow_income
import app.velor.core.designsystem.resources.ic_invoice
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.dayMonthText
import app.velor.core.designsystem.util.formatMoney
import app.velor.core.designsystem.util.fullMonthName
import app.velor.core.designsystem.util.monthInSentence
import app.velor.core.designsystem.util.relativeDayName
import app.velor.core.domain.finance.model.AlertEntry
import app.velor.core.domain.finance.model.AlertItem
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.notification.NotificationPermissionStatus
import app.velor.core.ui.notification.rememberNotificationPermission
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.home.presentation.ui.notifications.viewmodel.NotificationsIntent
import app.velor.feature.home.presentation.ui.notifications.viewmodel.NotificationsIntentReceiver
import app.velor.feature.home.presentation.ui.notifications.viewmodel.NotificationsStatus
import app.velor.feature.home.presentation.ui.notifications.viewmodel.NotificationsUiEvent
import app.velor.feature.home.presentation.ui.notifications.viewmodel.NotificationsUiState
import app.velor.feature.home.resources.Res
import app.velor.feature.home.resources.home_top_other
import app.velor.feature.home.resources.notifications_date
import app.velor.feature.home.resources.notifications_empty_text
import app.velor.feature.home.resources.notifications_empty_title
import app.velor.feature.home.resources.notifications_error_text
import app.velor.feature.home.resources.notifications_error_title
import app.velor.feature.home.resources.notifications_expected_on
import app.velor.feature.home.resources.notifications_paid
import app.velor.feature.home.resources.notifications_received
import app.velor.feature.home.resources.notifications_statement
import app.velor.feature.home.resources.notifications_statement_closing
import app.velor.feature.home.resources.notifications_title
import app.velor.feature.home.resources.notifications_unread_row
import app.velor.feature.home.resources.notifications_was_due
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

private val skeletonDayRows = listOf(1, 1, 1, 2, 1)

@Composable
internal fun NotificationsScreen(
    uiState: NotificationsUiState,
    uiEvent: Flow<NotificationsUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<NotificationsIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    onBack: () -> Unit = {},
) {
    UiEventsObserver(uiEvent) {
        when (it) {
            is NotificationsUiEvent.NavigateTo -> onNavigate(it.navigationModel)
        }
    }
    LifecycleResumeEffect(Unit) {
        onExecuteIntent(NotificationsIntent.VisibilityChanged(true))
        onPauseOrDispose { onExecuteIntent(NotificationsIntent.VisibilityChanged(false)) }
    }
    val permission = rememberNotificationPermission()
    AppScaffold(
        topBar = {
            ContentContainer(
                maxWidth = VelorTheme.sizing.maxWidthContent,
                header = {
                    ScreenHeader(
                        title = stringResource(Res.string.notifications_title),
                        compact = true,
                        onBack = onBack,
                    )
                },
            )
        },
    ) {
        ContentContainer(
            modifier = Modifier.fillMaxSize(),
            maxWidth = VelorTheme.sizing.maxWidthContent,
        ) {
            val blocked = permission.status == NotificationPermissionStatus.DENIED ||
                permission.status == NotificationPermissionStatus.NOT_REQUESTED
            val spacing = VelorTheme.spacing.md
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = spacing),
            ) {
                if (blocked && uiState.status == NotificationsStatus.Ready) {
                    item(key = "permission", contentType = "permission") {
                        NotificationsOffCard(
                            modifier = Modifier.padding(bottom = spacing),
                            onTurnOn = { permission.request() },
                        )
                    }
                }
                when {
                    uiState.status == NotificationsStatus.Error -> item(key = "error") {
                        ErrorState(
                            title = stringResource(Res.string.notifications_error_title),
                            text = stringResource(Res.string.notifications_error_text),
                            onRetry = { onExecuteIntent(NotificationsIntent.Retry) },
                        )
                    }
                    uiState.status == NotificationsStatus.Loading -> item(key = "loading") { NotificationsSkeleton() }
                    uiState.days.isEmpty() -> item(key = "empty") {
                        EmptyState(
                            title = stringResource(Res.string.notifications_empty_title),
                            text = stringResource(Res.string.notifications_empty_text),
                        )
                    }
                    else -> notificationDays(uiState, spacing, onExecuteIntent)
                }
            }
        }
    }
}

private fun LazyListScope.notificationDays(
    uiState: NotificationsUiState,
    spacing: Dp,
    onExecuteIntent: (Intent<NotificationsIntentReceiver>) -> Unit,
) {
    uiState.days.forEachIndexed { index, day ->
        item(key = day.day.toString(), contentType = "day") {
            SectionHeader(
                modifier = if (index == 0) Modifier else Modifier.padding(top = spacing),
                title = dayTitle(day.day, uiState.today),
            )
        }
        items(day.entries, key = { it.item.alertId }, contentType = { "entry" }) { entry ->
            NotificationRow(
                entry = entry,
                unread = entry.item.alertId in uiState.unreadIds,
                onClick = { onExecuteIntent(NotificationsIntent.OpenItem(entry.item)) },
            )
        }
    }
}

@Composable
private fun dayTitle(day: LocalDate, today: LocalDate?): String {
    relativeDayName(date = day, today = today)?.let { return it }
    val month = fullMonthName(day.month.ordinal + 1)
    return stringResource(Res.string.notifications_date, day.day, month.lowercase(), month)
}

@Composable
private fun NotificationRow(entry: AlertEntry, unread: Boolean, onClick: () -> Unit) {
    val item = entry.item
    ListRow(
        title = item.name ?: stringResource(Res.string.home_top_other),
        subtitle = rowDetails(item),
        icon = when {
            item.settled -> DesignSystemRes.drawable.ic_check
            item.type == AlertType.OVERDUE_PAYMENT -> DesignSystemRes.drawable.ic_alert
            item.type == AlertType.EXPECTED_INCOME -> DesignSystemRes.drawable.ic_flow_income
            else -> DesignSystemRes.drawable.ic_invoice
        },
        attention = unread,
        attentionColor = VelorTheme.colors.accent,
        attentionDescription = stringResource(Res.string.notifications_unread_row),
        onClick = onClick,
    )
}

@Composable
private fun rowDetails(item: AlertItem): String {
    val statementMonth = item.statementMonth
    val date = when {
        item.type == AlertType.STATEMENT_CLOSING ->
            stringResource(Res.string.notifications_statement_closing, dayMonthText(item.referenceDate))
        statementMonth != null ->
            stringResource(Res.string.notifications_statement, monthInSentence(statementMonth))
        item.type == AlertType.OVERDUE_PAYMENT ->
            stringResource(Res.string.notifications_was_due, dayMonthText(item.referenceDate))
        else -> stringResource(Res.string.notifications_expected_on, dayMonthText(item.referenceDate))
    }
    val amount = item.amountCents?.let { formatMoney(abs(it), item.currency) }
    val settled = if (!item.settled) {
        null
    } else if (item.type == AlertType.EXPECTED_INCOME) {
        stringResource(Res.string.notifications_received)
    } else {
        stringResource(Res.string.notifications_paid)
    }
    return listOfNotNull(date, amount, settled).joinToString(" · ")
}

@Composable
private fun NotificationsSkeleton() {
    Skeleton(
        loading = true,
        placeholder = {
            Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
                skeletonDayRows.forEachIndexed { day, rows ->
                    Column {
                        SectionHeaderSkeleton()
                        repeat(rows) { ListRowSkeleton(index = day + it) }
                    }
                }
            }
        },
        content = {},
    )
}
