package app.velor.feature.home.presentation.ui.home

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.account.AccountRow
import app.velor.core.designsystem.component.badge.AttentionDotBox
import app.velor.core.designsystem.component.badge.CountBadge
import app.velor.core.designsystem.component.badge.DueDayBadge
import app.velor.core.designsystem.component.badge.enums.DueUrgency
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.button.enums.IconButtonStyle
import app.velor.core.designsystem.component.currency.OtherCurrencies
import app.velor.core.designsystem.component.dialog.ConfirmDialog
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.empty.ErrorState
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.hero.BalanceHero
import app.velor.core.designsystem.component.hero.FreePerDayBreakdown
import app.velor.core.designsystem.component.hero.HeroCard
import app.velor.core.designsystem.component.ledger.LedgerEntryRow
import app.velor.core.designsystem.component.ledger.LedgerEntryKind
import app.velor.core.designsystem.component.ledger.OverduePaymentDialog
import app.velor.core.designsystem.component.list.SectionHeader
import app.velor.core.designsystem.component.ruler.MonthRuler
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.designsystem.component.skeleton.BalanceHeroSkeleton
import app.velor.core.designsystem.component.skeleton.LedgerRowSkeleton
import app.velor.core.designsystem.component.skeleton.SectionHeaderSkeleton
import app.velor.core.designsystem.component.skeleton.Skeleton
import app.velor.core.designsystem.component.skeleton.SkeletonBox
import app.velor.core.designsystem.component.skeleton.SkeletonSquare
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.designsystem.resources.hero_free_per_day
import app.velor.core.designsystem.resources.ic_bell
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.resources.ic_config_filled
import app.velor.core.designsystem.resources.ic_visibility
import app.velor.core.designsystem.resources.ic_visibility_off
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.currencySymbol
import app.velor.core.designsystem.util.dayMonthText
import app.velor.core.designsystem.util.formatMoney
import app.velor.core.designsystem.util.fullMonthName
import app.velor.core.designsystem.util.monthInSentence
import app.velor.core.designsystem.util.shortMonthName
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.root.RootNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import app.velor.core.router.navstack.LocalTabSelector
import app.velor.core.router.navstack.OnTabReselected
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.notification.NotificationPermissionStatus
import app.velor.core.ui.notification.rememberNotificationPermission
import app.velor.core.ui.resources.Res as UiRes
import app.velor.core.ui.resources.settings
import app.velor.core.ui.resources.settings_attention
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.home.presentation.ui.home.viewmodel.DueKind
import app.velor.feature.home.presentation.ui.home.viewmodel.HomeIntent
import app.velor.feature.home.presentation.ui.home.viewmodel.HomeIntentReceiver
import app.velor.feature.home.presentation.ui.home.viewmodel.HomeStatus
import app.velor.feature.home.presentation.ui.home.viewmodel.HomeUiEvent
import app.velor.feature.home.presentation.ui.home.viewmodel.HomeUiState
import app.velor.feature.home.presentation.ui.home.viewmodel.ResolveItem
import app.velor.feature.home.presentation.ui.home.viewmodel.TopCategory
import app.velor.feature.home.resources.Res
import app.velor.feature.home.resources.home_account_outside_total
import app.velor.feature.home.resources.home_accounts_forecast_short
import app.velor.feature.home.resources.home_accounts_title
import app.velor.feature.home.resources.home_due_expected_in
import app.velor.feature.home.resources.home_due_expected_today
import app.velor.feature.home.resources.home_due_in
import app.velor.feature.home.resources.home_due_late
import app.velor.feature.home.resources.home_due_overdue
import app.velor.feature.home.resources.home_due_statement
import app.velor.feature.home.resources.home_due_today
import app.velor.feature.home.resources.home_error_text
import app.velor.feature.home.resources.home_error_title
import app.velor.feature.home.resources.home_free_hint
import app.velor.feature.home.resources.home_hide_values
import app.velor.feature.home.resources.home_leftover_negative
import app.velor.feature.home.resources.home_leftover_positive
import app.velor.feature.home.resources.home_no_accounts_action
import app.velor.feature.home.resources.home_no_accounts_text
import app.velor.feature.home.resources.home_no_accounts_title
import app.velor.feature.home.resources.home_no_principal_text
import app.velor.feature.home.resources.home_no_principal_title
import app.velor.feature.home.resources.home_recent_all
import app.velor.feature.home.resources.home_recent_empty_action
import app.velor.feature.home.resources.home_recent_empty_text
import app.velor.feature.home.resources.home_recent_empty_title
import app.velor.feature.home.resources.home_recent_title
import app.velor.feature.home.resources.home_resolve_all
import app.velor.feature.home.resources.home_resolve_all_description
import app.velor.feature.home.resources.home_resolve_empty
import app.velor.feature.home.resources.home_resolve_title
import app.velor.feature.home.resources.home_resolve_totals
import app.velor.feature.home.resources.home_ruler_description
import app.velor.feature.home.resources.home_ruler_description_due
import app.velor.feature.home.resources.home_ruler_today
import app.velor.feature.home.resources.home_show_values
import app.velor.feature.home.resources.home_title
import app.velor.feature.home.resources.home_top_other
import app.velor.feature.home.resources.home_top_percent
import app.velor.feature.home.resources.home_top_title
import app.velor.feature.home.resources.home_top_value
import app.velor.feature.home.resources.notifications_ask_confirm
import app.velor.feature.home.resources.notifications_ask_dismiss
import app.velor.feature.home.resources.notifications_ask_text
import app.velor.feature.home.resources.notifications_ask_title
import app.velor.feature.home.resources.notifications_title
import app.velor.feature.home.resources.notifications_unread
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val SKELETON_ROWS = 3
private const val MAIN_COLUMN_WEIGHT = 1.6f
private val skeletonTopTitleLine = 14.dp
private val skeletonTopValueLine = 20.dp
private val skeletonTopTitleWidth = 124.dp
private val skeletonTopValueWidth = 168.dp

@Composable
internal fun HomeScreen(
    uiState: HomeUiState,
    uiEvent: Flow<HomeUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<HomeIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
) {
    val tabSelector = LocalTabSelector.current
    UiEventsObserver(uiEvent) {
        when (it) {
            is HomeUiEvent.NavigateTo -> onNavigate(it.navigationModel)
            is HomeUiEvent.OpenTab -> tabSelector.select(it.slot)
        }
    }
    var showBreakdown by rememberSaveable { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    OnTabReselected(RootTabSlot.HOME) { scrollState.animateScrollTo(0) }
    val wide = LocalWindowWidthClass.current == WindowWidthClass.Expanded
    ContentContainer(
        modifier = Modifier.fillMaxSize().verticalScroll(scrollState),
        maxWidth = if (wide) VelorTheme.sizing.maxWidthColumns else VelorTheme.sizing.maxWidthContent,
        header = { HomeHeader(uiState = uiState, onExecuteIntent = onExecuteIntent) },
    ) {
        Column(
            modifier = Modifier.padding(bottom = VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.lg),
        ) {
            when {
                uiState.status == HomeStatus.Error -> ErrorState(
                    title = stringResource(Res.string.home_error_title),
                    text = stringResource(Res.string.home_error_text),
                    onRetry = { onExecuteIntent(HomeIntent.Retry) },
                )
                uiState.status == HomeStatus.Loading -> HomeSkeleton()
                !uiState.hasAccounts -> EmptyState(
                    title = stringResource(Res.string.home_no_accounts_title),
                    text = stringResource(Res.string.home_no_accounts_text),
                    action = {
                        Button(
                            text = stringResource(Res.string.home_no_accounts_action),
                            onClick = { onExecuteIntent(HomeIntent.NewAccount) },
                        )
                    },
                )
                else -> HomeContent(
                    uiState = uiState,
                    onExecuteIntent = onExecuteIntent,
                    onOpenBreakdown = { showBreakdown = true },
                )
            }
        }
    }
    val today = uiState.today
    val breakdownAvailable = uiState.status == HomeStatus.Ready && uiState.hasAccounts && !uiState.noPrincipalAccounts
    LaunchedEffect(breakdownAvailable) { if (!breakdownAvailable) showBreakdown = false }
    if (showBreakdown && breakdownAvailable && today != null) {
        FreePerDaySheet(uiState = uiState, today = today, onDismiss = { showBreakdown = false })
    }
    if (uiState.alertsSupported) {
        NotificationsExplanation(
            visible = uiState.explanationPending && !showBreakdown && uiState.overduePayment == null,
            onAnswered = { onExecuteIntent(HomeIntent.NotificationsExplained) },
        )
    }
    OverduePaymentDialog(
        entry = uiState.overduePayment,
        today = uiState.today,
        onConfirm = { onExecuteIntent(HomeIntent.ConfirmOverduePayment(it)) },
        onDismiss = { onExecuteIntent(HomeIntent.DismissOverduePayment) },
    )
}

@Composable
private fun NotificationsExplanation(visible: Boolean, onAnswered: () -> Unit) {
    val permission = rememberNotificationPermission()
    if (!visible || permission.status != NotificationPermissionStatus.NOT_REQUESTED) return
    if (LocalMainNavBackStack.current.lastOrNull() != RootNavKey) return
    ConfirmDialog(
        title = stringResource(Res.string.notifications_ask_title),
        text = stringResource(Res.string.notifications_ask_text),
        confirmLabel = stringResource(Res.string.notifications_ask_confirm),
        dismissLabel = stringResource(Res.string.notifications_ask_dismiss),
        onConfirm = {
            permission.request()
            onAnswered()
        },
        onDismiss = onAnswered,
    )
}

@Composable
private fun HomeHeader(uiState: HomeUiState, onExecuteIntent: (Intent<HomeIntentReceiver>) -> Unit) {
    val hidden = LocalPrivacy.current
    val title = uiState.today?.let { fullMonthName(it.month.ordinal + 1) } ?: stringResource(Res.string.home_title)
    ScreenHeader(
        title = title,
        shrinkTitle = true,
        actions = {
            IconButton(
                style = if (hidden) IconButtonStyle.Filled else IconButtonStyle.Outlined,
                onClick = { onExecuteIntent(HomeIntent.SetHideValues(!hidden)) },
            ) {
                Icon(
                    painter = painterResource(
                        if (hidden) {
                            DesignSystemRes.drawable.ic_visibility_off
                        } else {
                            DesignSystemRes.drawable.ic_visibility
                        },
                    ),
                    contentDescription = stringResource(
                        if (hidden) Res.string.home_show_values else Res.string.home_hide_values,
                    ),
                )
            }
            if (uiState.alertsSupported) {
                IconButton(onClick = { onExecuteIntent(HomeIntent.OpenNotifications) }) {
                    AttentionDotBox(
                        visible = uiState.unreadAlerts > 0,
                        color = VelorTheme.colors.accent,
                        description = pluralStringResource(
                            Res.plurals.notifications_unread,
                            uiState.unreadAlerts,
                            uiState.unreadAlerts,
                        ),
                    ) {
                        Icon(
                            painter = painterResource(DesignSystemRes.drawable.ic_bell),
                            contentDescription = stringResource(Res.string.notifications_title),
                        )
                    }
                }
            }
            if (LocalWindowWidthClass.current == WindowWidthClass.Compact) {
                IconButton(onClick = { onExecuteIntent(HomeIntent.OpenSettings) }) {
                    AttentionDotBox(
                        visible = uiState.syncAttention,
                        description = stringResource(UiRes.string.settings_attention),
                    ) {
                        Icon(
                            painter = painterResource(DesignSystemRes.drawable.ic_config_filled),
                            contentDescription = stringResource(UiRes.string.settings),
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun HomeContent(
    uiState: HomeUiState,
    onExecuteIntent: (Intent<HomeIntentReceiver>) -> Unit,
    onOpenBreakdown: () -> Unit,
) {
    val today = uiState.today ?: return
    val hero = @Composable { HomeHero(uiState, today, onExecuteIntent, onOpenBreakdown) }
    val toResolve = @Composable { ToResolveSection(uiState, onExecuteIntent) }
    val topCategory = @Composable { TopCategorySection(uiState, onExecuteIntent) }
    val accounts = @Composable { AccountsSection(uiState, onExecuteIntent) }
    val recent = @Composable { RecentSection(uiState, onExecuteIntent) }
    if (LocalWindowWidthClass.current == WindowWidthClass.Expanded) {
        HomeColumns(
            main = {
                hero()
                recent()
            },
            side = {
                toResolve()
                topCategory()
                accounts()
            },
        )
    } else {
        hero()
        toResolve()
        topCategory()
        accounts()
        recent()
    }
}

@Composable
private fun HomeColumns(main: @Composable () -> Unit, side: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.lg)) {
        Column(
            modifier = Modifier.weight(MAIN_COLUMN_WEIGHT).semantics { isTraversalGroup = true },
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.lg),
        ) { main() }
        Column(
            modifier = Modifier.weight(1f).semantics { isTraversalGroup = true },
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.lg),
        ) { side() }
    }
}

@Composable
private fun HomeHero(
    uiState: HomeUiState,
    today: LocalDate,
    onExecuteIntent: (Intent<HomeIntentReceiver>) -> Unit,
    onOpenBreakdown: () -> Unit,
) {
    val openAccounts = { onExecuteIntent(HomeIntent.OpenAccounts) }
    if (uiState.noPrincipalAccounts) {
        NoPrincipalHero(uiState = uiState, onOtherCurrenciesClick = openAccounts)
    } else {
        LaunchedEffect(Unit) {
            if (uiState.animateEntry) {
                withFrameNanos { }
                onExecuteIntent(HomeIntent.EntryAnimationShown)
            }
        }
        BalanceHero(
            balanceCents = uiState.balanceCents,
            freePerDayCents = uiState.freePerDayCents,
            freePerDayHint = pluralStringResource(Res.plurals.home_free_hint, uiState.daysLeft, uiState.daysLeft),
            incomeCents = uiState.incomeCents,
            expenseCents = uiState.expenseCents,
            currencyCode = uiState.currencyCode,
            pace = uiState.pace,
            otherCurrencies = uiState.otherCurrencies,
            onOtherCurrenciesClick = openAccounts,
            onFreePerDayClick = onOpenBreakdown,
            animateEntry = uiState.animateEntry,
            ruler = {
                MonthRuler(
                    days = today.yearMonth.numberOfDays,
                    today = today.day,
                    levels = uiState.rulerLevels,
                    markedDays = uiState.dueDays,
                    centerLabel = stringResource(Res.string.home_ruler_today, today.day),
                    contentDescription = rulerDescription(uiState.dueDays.size),
                    onDayClick = { onExecuteIntent(HomeIntent.OpenDay(it)) },
                    animateEntry = uiState.animateEntry,
                )
            },
        )
    }
}

@Composable
private fun ToResolveSection(uiState: HomeUiState, onExecuteIntent: (Intent<HomeIntentReceiver>) -> Unit) {
    val onPay: (String) -> Unit = { onExecuteIntent(HomeIntent.PayEntry(it)) }
    Column {
        SectionHeader(
            title = stringResource(Res.string.home_resolve_title),
            badges = {
                DueUrgency.entries.forEach { urgency ->
                    val count = when (urgency) {
                        DueUrgency.Overdue -> uiState.overdueCount
                        DueUrgency.Today -> uiState.todayCount
                        DueUrgency.Later -> uiState.laterCount
                    }
                    if (count > 0) CountBadge(count = count, urgency = urgency)
                }
            },
            actionLabel = stringResource(Res.string.home_resolve_all).takeIf { uiState.toResolveCount > 0 },
            actionDescription = uiState.toResolveCount.takeIf { it > 0 }?.let {
                pluralStringResource(Res.plurals.home_resolve_all_description, it, it)
            },
            onAction = { onExecuteIntent(HomeIntent.OpenToResolve) },
        )
        if (uiState.toResolve.isEmpty()) {
            Text(
                modifier = Modifier.padding(vertical = VelorTheme.spacing.md, horizontal = VelorTheme.spacing.xxs),
                text = stringResource(Res.string.home_resolve_empty),
                variant = TextVariant.Body,
            )
        }
        if (uiState.toResolveTotals.size > 1 && !LocalPrivacy.current) {
            val totals = uiState.toResolveTotals.joinToString(" · ") {
                formatMoney(it.cents, it.currency, showPlus = true)
            }
            Text(
                modifier = Modifier.padding(
                    start = VelorTheme.spacing.xxs,
                    top = VelorTheme.spacing.xs,
                    end = VelorTheme.spacing.xxs,
                ),
                text = stringResource(Res.string.home_resolve_totals, totals),
                variant = TextVariant.Caption,
                color = VelorTheme.colors.muted,
            )
        }
        uiState.toResolve.forEach { item ->
            LedgerEntryRow(
                entry = item.entry,
                note = dueText(item, uiState.today),
                leading = {
                    DueDayBadge(
                        day = item.dueDate.day,
                        month = shortMonthName(item.dueDate.month.ordinal + 1).uppercase(),
                        urgency = item.due.urgency(),
                        income = item.entry.kind == LedgerEntryKind.Income,
                    )
                },
                onPay = { onPay(item.entry.id) },
                onClick = { onExecuteIntent(HomeIntent.OpenEntry(item.entry.id)) },
            )
        }
    }
}

@Composable
private fun TopCategorySection(uiState: HomeUiState, onExecuteIntent: (Intent<HomeIntentReceiver>) -> Unit) {
    uiState.topCategory?.let { top ->
        TopCategoryRow(
            top = top,
            currencyCode = uiState.currencyCode,
            onClick = { onExecuteIntent(HomeIntent.OpenInsights) },
        )
    }
}

@Composable
private fun AccountsSection(uiState: HomeUiState, onExecuteIntent: (Intent<HomeIntentReceiver>) -> Unit) {
    Column {
        SectionHeader(title = stringResource(Res.string.home_accounts_title))
        val forecastLabel = stringResource(Res.string.home_accounts_forecast_short)
        val outsideTotal = stringResource(Res.string.home_account_outside_total)
        uiState.accounts.forEach { account ->
            AccountRow(
                sigla = account.sigla,
                logoUrl = account.logoUrl,
                name = account.name,
                type = listOfNotNull(account.institutionName, outsideTotal.takeIf { !account.includeInTotal })
                    .joinToString(" · "),
                balanceCents = account.balanceCents,
                currencyCode = account.currencyCode,
                forecastLabel = forecastLabel,
                forecastCents = account.forecastCents,
                onClick = { onExecuteIntent(HomeIntent.OpenAccount(account.id)) },
            )
        }
    }
}

@Composable
private fun RecentSection(uiState: HomeUiState, onExecuteIntent: (Intent<HomeIntentReceiver>) -> Unit) {
    val onPay: (String) -> Unit = { onExecuteIntent(HomeIntent.PayEntry(it)) }
    val onMarkPending: (String) -> Unit = { onExecuteIntent(HomeIntent.MarkEntryPending(it)) }
    Column {
        SectionHeader(
            title = stringResource(Res.string.home_recent_title),
            actionLabel = stringResource(Res.string.home_recent_all).takeIf { uiState.recent.isNotEmpty() },
            onAction = { onExecuteIntent(HomeIntent.OpenLedger) },
        )
        if (uiState.recent.isEmpty()) {
            EmptyState(
                title = stringResource(Res.string.home_recent_empty_title),
                text = stringResource(Res.string.home_recent_empty_text),
                action = {
                    Button(
                        text = stringResource(Res.string.home_recent_empty_action),
                        onClick = { onExecuteIntent(HomeIntent.Launch) },
                    )
                },
            )
        }
        uiState.recent.forEach { entry ->
            LedgerEntryRow(
                entry = entry,
                onPay = { onPay(entry.id) },
                onMarkPending = { onMarkPending(entry.id) },
                onClick = { onExecuteIntent(HomeIntent.OpenEntry(entry.id)) },
            )
        }
    }
}

@Composable
private fun NoPrincipalHero(uiState: HomeUiState, onOtherCurrenciesClick: () -> Unit) {
    val colors = VelorTheme.colors
    val symbol = currencySymbol(uiState.currencyCode)
    HeroCard {
        Text(
            modifier = Modifier.semantics { heading() },
            text = stringResource(Res.string.home_no_principal_title, symbol),
            variant = TextVariant.BodyMedium,
            color = colors.onHero,
        )
        Text(
            text = stringResource(Res.string.home_no_principal_text, symbol),
            variant = TextVariant.Caption,
            color = colors.heroMuted,
        )
        OtherCurrencies(amounts = uiState.otherCurrencies, onClick = onOtherCurrenciesClick)
    }
}

@Composable
private fun TopCategoryRow(top: TopCategory, currencyCode: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    val hidden = LocalPrivacy.current
    val name = top.name ?: stringResource(Res.string.home_top_other)
    val title = stringResource(Res.string.home_top_title)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(VelorTheme.stroke.hairline, VelorTheme.colors.line, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = VelorTheme.spacing.md, vertical = VelorTheme.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
            Text(text = title, variant = TextVariant.Kicker)
            Text(
                text = if (hidden) {
                    name
                } else {
                    stringResource(Res.string.home_top_value, name, formatMoney(top.cents, currencyCode))
                },
                variant = TextVariant.BodyMedium,
            )
        }
        if (!hidden) {
            Text(
                text = stringResource(Res.string.home_top_percent, "${top.percent}%"),
                variant = TextVariant.MonoCaption,
                color = VelorTheme.colors.muted,
            )
        }
        Icon(
            modifier = Modifier.size(VelorTheme.sizing.iconSm),
            painter = painterResource(DesignSystemRes.drawable.ic_chevron_right),
            contentDescription = null,
            tint = VelorTheme.colors.muted,
        )
    }
}

private fun DueKind.urgency() = when (this) {
    DueKind.Overdue -> DueUrgency.Overdue
    DueKind.Today -> DueUrgency.Today
    DueKind.Upcoming, DueKind.Statement -> DueUrgency.Later
}

@Composable
private fun rulerDescription(dueDays: Int): String =
    if (dueDays == 0) {
        stringResource(Res.string.home_ruler_description)
    } else {
        pluralStringResource(Res.plurals.home_ruler_description_due, dueDays, dueDays)
    }

@Composable
private fun FreePerDaySheet(uiState: HomeUiState, today: LocalDate, onDismiss: () -> Unit) {
    val monthName = monthInSentence(today.yearMonth)
    val shortfall = !LocalPrivacy.current && uiState.forecastResultCents < 0L
    AdaptiveSheet(title = stringResource(DesignSystemRes.string.hero_free_per_day), onDismiss = onDismiss) {
        FreePerDayBreakdown(
            incomeCents = uiState.incomeCents,
            pendingIncomeCents = uiState.pendingIncomeCents,
            expenseCents = uiState.expenseCents,
            pendingExpenseCents = uiState.pendingExpenseCents,
            daysLeft = uiState.daysLeft,
            freePerDayCents = uiState.freePerDayCents,
            leftoverLabel = stringResource(
                if (shortfall) Res.string.home_leftover_negative else Res.string.home_leftover_positive,
                monthName,
            ),
            lastDayLabel = dayMonthText(today.yearMonth.lastDay),
            currencyCode = uiState.currencyCode,
        )
    }
}

@Composable
private fun dueText(item: ResolveItem, today: LocalDate?): String {
    val income = item.entry.kind == LedgerEntryKind.Income
    val days = today?.daysUntil(item.dueDate) ?: 0
    return when (item.due) {
        DueKind.Overdue -> pluralStringResource(
            if (income) Res.plurals.home_due_late else Res.plurals.home_due_overdue,
            -days,
            -days,
        )
        DueKind.Today -> stringResource(
            if (income) Res.string.home_due_expected_today else Res.string.home_due_today,
        )
        DueKind.Upcoming -> pluralStringResource(
            if (income) Res.plurals.home_due_expected_in else Res.plurals.home_due_in,
            days,
            days,
        )
        DueKind.Statement -> item.statementMonth?.let { month ->
            stringResource(Res.string.home_due_statement, monthInSentence(month))
        }.orEmpty()
    }
}

@Composable
private fun HomeSkeleton() {
    Skeleton(
        loading = true,
        placeholder = {
            if (LocalWindowWidthClass.current == WindowWidthClass.Expanded) {
                HomeColumns(
                    main = {
                        BalanceHeroSkeleton()
                        ListSkeleton()
                    },
                    side = {
                        ListSkeleton()
                        TopCategorySkeleton()
                    },
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.lg)) {
                    BalanceHeroSkeleton()
                    ListSkeleton()
                    TopCategorySkeleton()
                }
            }
        },
        content = {},
    )
}

@Composable
private fun ListSkeleton() {
    Column {
        SectionHeaderSkeleton(withAction = true)
        repeat(SKELETON_ROWS) { LedgerRowSkeleton(index = it) }
    }
}

@Composable
private fun TopCategorySkeleton() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(VelorTheme.stroke.hairline, VelorTheme.colors.line, RoundedCornerShape(VelorTheme.radius.large))
            .padding(horizontal = VelorTheme.spacing.md, vertical = VelorTheme.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkeletonSquare(size = VelorTheme.sizing.controlSm, cornerRadius = VelorTheme.radius.medium)
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
            Box(modifier = Modifier.height(skeletonTopTitleLine), contentAlignment = Alignment.CenterStart) {
                SkeletonBox(width = skeletonTopTitleWidth, height = VelorTheme.spacing.sm)
            }
            Box(modifier = Modifier.height(skeletonTopValueLine), contentAlignment = Alignment.CenterStart) {
                SkeletonBox(width = skeletonTopValueWidth, height = VelorTheme.spacing.md)
            }
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        HomeScreen(uiState = HomeUiState())
    }
}
