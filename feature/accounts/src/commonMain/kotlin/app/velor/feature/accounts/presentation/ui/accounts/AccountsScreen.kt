package app.velor.feature.accounts.presentation.ui.accounts

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import app.velor.core.designsystem.component.account.AccountCard
import app.velor.core.designsystem.component.account.AccountCompactRow
import app.velor.core.designsystem.component.account.AccountRow
import app.velor.core.designsystem.component.account.AccountTypeIcon
import app.velor.core.designsystem.component.account.label
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.currency.CurrencyGroupHeader
import app.velor.core.designsystem.component.card.AmountPair
import app.velor.core.designsystem.component.card.Card
import app.velor.core.designsystem.component.delta.DeltaLabel
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.list.CollapsibleSection
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.skeleton.LedgerRowSkeleton
import app.velor.core.designsystem.component.skeleton.Skeleton
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalReduceMotion
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.resources.ic_add
import app.velor.core.designsystem.resources.ic_archive
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.accounts.presentation.mapper.AccountItem
import app.velor.feature.accounts.presentation.ui.accounts.viewmodel.AccountsIntent
import app.velor.feature.accounts.presentation.ui.accounts.viewmodel.AccountsIntentReceiver
import app.velor.feature.accounts.presentation.ui.accounts.viewmodel.AccountsStatus
import app.velor.feature.accounts.presentation.ui.accounts.viewmodel.AccountsUiEvent
import app.velor.feature.accounts.presentation.ui.accounts.viewmodel.AccountsUiState
import app.velor.feature.accounts.presentation.ui.component.trend
import app.velor.feature.accounts.presentation.ui.component.trendOf
import app.velor.feature.accounts.presentation.ui.component.weight
import app.velor.feature.accounts.resources.Res
import app.velor.feature.accounts.resources.account_badge_closing
import app.velor.feature.accounts.resources.account_badge_day1
import app.velor.feature.accounts.resources.account_closing_day
import app.velor.feature.accounts.resources.account_installments_day1
import app.velor.feature.accounts.resources.account_outside_total
import app.velor.feature.accounts.resources.accounts_archived
import app.velor.feature.accounts.resources.accounts_empty_action
import app.velor.feature.accounts.resources.accounts_empty_text
import app.velor.feature.accounts.resources.accounts_empty_title
import app.velor.feature.accounts.resources.accounts_error_text
import app.velor.feature.accounts.resources.accounts_error_title
import app.velor.feature.accounts.resources.accounts_forecast
import app.velor.feature.accounts.resources.accounts_forecast_short
import app.velor.feature.accounts.resources.accounts_new
import app.velor.feature.accounts.resources.accounts_title
import app.velor.feature.accounts.resources.accounts_today
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.ui.resources.try_again
import app.velor.core.ui.resources.unread_records_notice
import app.velor.core.designsystem.util.dayMonthText
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.ui.resources.Res as UiRes

private const val SKELETON_ROWS = 4
private const val MIN_GRID_COLUMNS = 2
private const val MAX_GRID_COLUMNS = 3
private const val CARD_MIN_WIDTH_TILES = 3
private const val LAYOUT_FRAMES = 2
private const val REVEAL_MILLIS = 300

private class RevealAnchors {
    var viewport: LayoutCoordinates? = null
    var section: LayoutCoordinates? = null
    var requested = false
}

@Composable
internal fun AccountsScreen(
    uiState: AccountsUiState,
    uiEvent: Flow<AccountsUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<AccountsIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
) {
    UiEventsObserver(uiEvent) {
        when (it) {
            is AccountsUiEvent.NavigateTo -> onNavigate(it.navigationModel)
        }
    }
    val newLabel = stringResource(Res.string.accounts_new)
    val widthClass = LocalWindowWidthClass.current
    val scrollState = rememberScrollState()
    val anchors = remember { RevealAnchors() }
    RevealArchivedEffect(expanded = uiState.archivedExpanded, scrollState = scrollState, anchors = anchors)
    ContentContainer(
        modifier = Modifier.fillMaxSize().onPlaced { anchors.viewport = it }.verticalScroll(scrollState),
        maxWidth = if (widthClass == WindowWidthClass.Compact) VelorTheme.sizing.maxWidthContent else Dp.Unspecified,
        header = {
            ScreenHeader(
                title = stringResource(Res.string.accounts_title),
                actions = {
                    IconButton(onClick = { onExecuteIntent(AccountsIntent.NewAccount) }) {
                        Icon(
                            modifier = Modifier.size(VelorTheme.sizing.iconMd),
                            painter = painterResource(DesignSystemRes.drawable.ic_add),
                            contentDescription = newLabel,
                        )
                    }
                },
            )
        },
    ) {
        Column(
            modifier = Modifier.padding(bottom = VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
        ) {
            if (uiState.status == AccountsStatus.Ready && uiState.hasUnreadRecords) UnreadRecordsNotice()
            when {
                uiState.status == AccountsStatus.Error -> EmptyState(
                    title = stringResource(Res.string.accounts_error_title),
                    text = stringResource(Res.string.accounts_error_text),
                    action = {
                        Button(
                            text = stringResource(UiRes.string.try_again),
                            onClick = { onExecuteIntent(AccountsIntent.Retry) },
                        )
                    },
                )
                uiState.status == AccountsStatus.Loading -> AccountsSkeleton()
                uiState.isEmpty -> EmptyState(
                    title = stringResource(Res.string.accounts_empty_title),
                    text = stringResource(Res.string.accounts_empty_text),
                    action = {
                        Button(
                            text = stringResource(Res.string.accounts_empty_action),
                            onClick = { onExecuteIntent(AccountsIntent.NewAccount) },
                        )
                    },
                )
                else -> AccountsContent(
                    uiState = uiState,
                    widthClass = widthClass,
                    anchors = anchors,
                    onExecuteIntent = onExecuteIntent,
                )
            }
        }
    }
}

@Composable
private fun RevealArchivedEffect(expanded: Boolean, scrollState: ScrollState, anchors: RevealAnchors) {
    val reduceMotion = LocalReduceMotion.current
    LaunchedEffect(expanded) {
        if (!expanded || !anchors.requested) return@LaunchedEffect
        anchors.requested = false
        repeat(LAYOUT_FRAMES) { withFrameNanos {} }
        val viewport = anchors.viewport?.takeIf { it.isAttached } ?: return@LaunchedEffect
        val section = anchors.section?.takeIf { it.isAttached } ?: return@LaunchedEffect
        val target = scrollState.value + viewport.localPositionOf(section, Offset.Zero).y
        if (reduceMotion) scrollState.scrollTo(target.roundToInt()) else scrollState.followGrowthTo(target)
    }
}

// Not animateScrollTo: it stops at the first frame the still expanding content cannot scroll any further.
private suspend fun ScrollState.followGrowthTo(target: Float) {
    scroll {
        val start = value.toFloat()
        animate(initialValue = 0f, targetValue = 1f, animationSpec = tween(REVEAL_MILLIS)) { fraction, _ ->
            scrollBy(start + (target - start) * fraction - value)
        }
    }
}

@Composable
private fun UnreadRecordsNotice() {
    Card {
        Text(text = stringResource(UiRes.string.unread_records_notice), variant = TextVariant.Caption)
    }
}

@Composable
private fun AccountsContent(
    uiState: AccountsUiState,
    widthClass: WindowWidthClass,
    anchors: RevealAnchors,
    onExecuteIntent: (Intent<AccountsIntentReceiver>) -> Unit,
) {
    val forecastDate = uiState.forecastDate
    val forecastLabel = stringResource(Res.string.accounts_forecast, forecastDate?.let { dayMonthText(it) }.orEmpty())
    val change = uiState.totalForecastChangeCents?.let { trendOf(it, forecastDate, uiState.principalCurrency) }
    if (uiState.hasPrincipalAccounts) {
        AmountPair(
            startLabel = stringResource(Res.string.accounts_today),
            startCents = uiState.totalBalanceCents,
            endLabel = forecastLabel,
            endCents = uiState.totalForecastCents,
            currencyCode = uiState.principalCurrency,
            endNote = change?.let {
                {
                    DeltaLabel(
                        text = it.text,
                        trend = it.trend,
                        description = it.description,
                        positiveWhenUp = true,
                        sensitive = true,
                    )
                }
            },
        )
    }
    if (uiState.active.isNotEmpty()) {
        AccountList(items = uiState.active, forecastDate = forecastDate, widthClass = widthClass, onExecuteIntent)
    }
    uiState.otherGroups.forEach { group ->
        CurrencyGroupHeader(
            currencyCode = group.currency,
            totalCents = group.totalBalanceCents.takeIf { group.showTotal },
        )
        AccountList(items = group.items, forecastDate = forecastDate, widthClass = widthClass, onExecuteIntent)
    }
    if (uiState.archived.isNotEmpty()) {
        CollapsibleSection(
            modifier = Modifier.onPlaced { anchors.section = it },
            title = stringResource(Res.string.accounts_archived),
            count = uiState.archived.size,
            icon = DesignSystemRes.drawable.ic_archive,
            expanded = uiState.archivedExpanded,
            onExpandedChange = {
                anchors.requested = it
                onExecuteIntent(AccountsIntent.SetArchivedExpanded(it))
            },
        ) {
            ArchivedList(items = uiState.archived, widthClass = widthClass, onExecuteIntent = onExecuteIntent)
        }
    }
}

@Composable
private fun AccountList(
    items: List<AccountItem>,
    forecastDate: LocalDate?,
    widthClass: WindowWidthClass,
    onExecuteIntent: (Intent<AccountsIntentReceiver>) -> Unit,
) {
    AdaptiveAccounts(
        widthClass = widthClass,
        list = { CompactList(items = items, forecastDate = forecastDate, onExecuteIntent = onExecuteIntent) },
        grid = { columns ->
            CardGrid(items = items, forecastDate = forecastDate, columns = columns, onExecuteIntent = onExecuteIntent)
        },
    )
}

@Composable
private fun ArchivedList(
    items: List<AccountItem>,
    widthClass: WindowWidthClass,
    onExecuteIntent: (Intent<AccountsIntentReceiver>) -> Unit,
) {
    AdaptiveAccounts(
        widthClass = widthClass,
        list = { Column { items.forEach { ArchivedRow(item = it, onExecuteIntent = onExecuteIntent) } } },
        grid = { columns ->
            AccountGrid(
                modifier = Modifier.padding(top = VelorTheme.spacing.sm),
                items = items,
                columns = columns,
                rowSpacing = VelorTheme.spacing.sm,
            ) { item, modifier ->
                ArchivedRow(modifier = modifier, item = item, outlined = true, onExecuteIntent = onExecuteIntent)
            }
        },
    )
}

@Composable
private fun ArchivedRow(
    modifier: Modifier = Modifier,
    item: AccountItem,
    outlined: Boolean = false,
    onExecuteIntent: (Intent<AccountsIntentReceiver>) -> Unit,
) {
    AccountCompactRow(
        modifier = modifier,
        sigla = item.sigla,
        logoUrl = item.logoUrl,
        name = item.name,
        balanceCents = item.balanceCents,
        currencyCode = item.currency,
        outlined = outlined,
        unsent = item.unsent,
        onClick = { onExecuteIntent(AccountsIntent.OpenAccount(item.id)) },
    )
}

@Composable
private fun AdaptiveAccounts(
    widthClass: WindowWidthClass,
    list: @Composable () -> Unit,
    grid: @Composable (columns: Int) -> Unit,
) {
    BoxWithConstraints {
        val gap = VelorTheme.spacing.md
        val cardMinWidth = VelorTheme.sizing.tileMinWidth * CARD_MIN_WIDTH_TILES
        val columns = ((maxWidth + gap) / (cardMinWidth + gap)).toInt().coerceAtMost(MAX_GRID_COLUMNS)
        if (widthClass == WindowWidthClass.Compact || columns < MIN_GRID_COLUMNS) list() else grid(columns)
    }
}

@Composable
private fun AccountGrid(
    modifier: Modifier = Modifier,
    items: List<AccountItem>,
    columns: Int,
    rowSpacing: Dp,
    cell: @Composable (item: AccountItem, modifier: Modifier) -> Unit,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(rowSpacing)) {
        items.chunked(columns).forEach { rowItems ->
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
            ) {
                rowItems.forEach { item -> cell(item, Modifier.weight(1f).fillMaxHeight()) }
                repeat(columns - rowItems.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun CompactList(
    items: List<AccountItem>,
    forecastDate: LocalDate?,
    onExecuteIntent: (Intent<AccountsIntentReceiver>) -> Unit,
) {
    val forecastLabel = stringResource(Res.string.accounts_forecast_short)
    val outsideTotal = stringResource(Res.string.account_outside_total)
    Column {
        items.forEach { item ->
            AccountRow(
                sigla = item.sigla,
                logoUrl = item.logoUrl,
                name = item.name,
                type = outsideTotal.takeIf { !item.includeInTotal },
                balanceCents = item.balanceCents,
                currencyCode = item.currency,
                forecastLabel = forecastLabel,
                forecastCents = item.forecastCents,
                typeIcon = { AccountTypeIcon(kind = item.kind) },
                weight = item.weight(),
                trend = item.trend(forecastDate),
                unsent = item.unsent,
                onClick = { onExecuteIntent(AccountsIntent.OpenAccount(item.id)) },
            )
        }
    }
}

@Composable
private fun CardGrid(
    items: List<AccountItem>,
    forecastDate: LocalDate?,
    columns: Int,
    onExecuteIntent: (Intent<AccountsIntentReceiver>) -> Unit,
) {
    val forecastLabel = stringResource(
        Res.string.accounts_forecast,
        forecastDate?.let { dayMonthText(it) }.orEmpty(),
    )
    val outsideTotal = stringResource(Res.string.account_outside_total)
    val day1 = stringResource(Res.string.account_badge_day1)
    val day1Description = stringResource(Res.string.account_installments_day1)
    AccountGrid(items = items, columns = columns, rowSpacing = VelorTheme.spacing.md) { item, modifier ->
        AccountCard(
            modifier = modifier,
            sigla = item.sigla,
            logoUrl = item.logoUrl,
            name = item.name,
            type = listOfNotNull(
                item.kind.label(),
                outsideTotal.takeIf { !item.includeInTotal },
            ).joinToString(" · "),
            badge = item.statementClosingDay?.let { stringResource(Res.string.account_badge_closing, it) }
                ?: day1.takeIf { item.settlesInstallments },
            badgeDescription = item.statementClosingDay
                ?.let { stringResource(Res.string.account_closing_day, it) }
                ?: day1Description.takeIf { item.settlesInstallments },
            balanceCents = item.balanceCents,
            currencyCode = item.currency,
            forecastLabel = forecastLabel,
            forecastCents = item.forecastCents,
            typeIcon = { AccountTypeIcon(kind = item.kind, contentDescription = null) },
            weight = item.weight(),
            trend = item.trend(forecastDate),
            unsent = item.unsent,
            onClick = { onExecuteIntent(AccountsIntent.OpenAccount(item.id)) },
        )
    }
}

@Composable
private fun AccountsSkeleton() {
    Skeleton(
        loading = true,
        placeholder = {
            Column {
                repeat(SKELETON_ROWS) { LedgerRowSkeleton(index = it) }
            }
        },
        content = {},
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        AccountsScreen(
            uiState = AccountsUiState(
                status = AccountsStatus.Ready,
                totalBalanceCents = 1245030,
                totalForecastCents = 1102000,
                forecastDate = LocalDate(2026, 12, 31),
                active = listOf(
                    AccountItem(
                        id = "1", sigla = "NU", name = "Nubank", kind = AccountKind.CHECKING, logoUrl = null,
                        institutionName = null, balanceCents = 1245030, forecastCents = 1102000,
                        includeInTotal = true, settlesInstallments = true, archived = false,
                    ),
                ),
                archived = listOf(
                    AccountItem(
                        id = "2", sigla = "C6", name = "C6 Bank", kind = AccountKind.CHECKING, logoUrl = null,
                        institutionName = null, balanceCents = 1240, forecastCents = 1240,
                        includeInTotal = true, settlesInstallments = false, archived = true,
                    ),
                ),
                archivedExpandedChoice = true,
            ),
        )
    }
}
