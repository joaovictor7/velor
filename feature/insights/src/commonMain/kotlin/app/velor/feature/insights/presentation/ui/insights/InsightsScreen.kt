package app.velor.feature.insights.presentation.ui.insights

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.category.CategoryBadge
import app.velor.core.designsystem.component.category.drawable
import app.velor.core.designsystem.component.change.ChangeRow
import app.velor.core.designsystem.component.chart.Bar
import app.velor.core.designsystem.component.chart.BarChart
import app.velor.core.designsystem.component.chart.BarGroup
import app.velor.core.designsystem.component.chart.RankingBar
import app.velor.core.designsystem.component.chart.enums.DeltaTrend
import app.velor.core.designsystem.component.chip.Chip
import app.velor.core.designsystem.component.chip.RemovableChip
import app.velor.core.designsystem.component.currency.CurrencyScopeNote
import app.velor.core.designsystem.component.delta.DeltaLabel
import app.velor.core.designsystem.component.delta.ValueWithDelta
import app.velor.core.designsystem.component.dialog.DateRangeDialog
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.header.CalendarButton
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.progress.ProgressLine
import app.velor.core.designsystem.component.progress.enums.ProgressThickness
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.segmented.SegmentedControl
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.skeleton.BarChartSkeleton
import app.velor.core.designsystem.component.skeleton.RankingBarSkeleton
import app.velor.core.designsystem.component.skeleton.Skeleton
import app.velor.core.designsystem.component.skeleton.SkeletonBox
import app.velor.core.designsystem.component.skeleton.SkeletonSquare
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.designsystem.resources.ic_filter
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.currencySymbol
import app.velor.core.designsystem.util.dayMonthText
import app.velor.core.designsystem.util.dayMonthYearText
import app.velor.core.designsystem.util.formatMoney
import app.velor.core.designsystem.util.fullMonthName
import app.velor.core.designsystem.util.shortMonthName
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.domain.finance.model.CategoryIcon
import app.velor.core.domain.finance.rule.InsightsPeriod
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.insights.CategoryInsightNavKey
import app.velor.core.router.navstack.LocalTabReselections
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.resources.Res as UiRes
import app.velor.core.ui.resources.try_again
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.insights.presentation.ui.insights.viewmodel.FlowBar
import app.velor.feature.insights.presentation.ui.insights.viewmodel.Highlight
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsAccount
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsData
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsEmpty
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsEntry
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsIntent
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsIntentReceiver
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsStatus
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsTab
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsUiEvent
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsUiState
import app.velor.feature.insights.resources.Res
import app.velor.feature.insights.resources.insights_accounts_all
import app.velor.feature.insights.resources.insights_accounts_title
import app.velor.feature.insights.resources.insights_after_today
import app.velor.feature.insights.resources.insights_after_today_hidden
import app.velor.feature.insights.resources.insights_apply
import app.velor.feature.insights.resources.insights_by_category
import app.velor.feature.insights.resources.insights_clear
import app.velor.feature.insights.resources.insights_consider_confirmed
import app.velor.feature.insights.resources.insights_consider_pending
import app.velor.feature.insights.resources.insights_consider_title
import app.velor.feature.insights.resources.insights_custom_from
import app.velor.feature.insights.resources.insights_custom_to
import app.velor.feature.insights.resources.insights_drop
import app.velor.feature.insights.resources.insights_drop_hidden
import app.velor.feature.insights.resources.insights_drop_note
import app.velor.feature.insights.resources.insights_drop_reason
import app.velor.feature.insights.resources.insights_empty_income_text
import app.velor.feature.insights.resources.insights_empty_income_title
import app.velor.feature.insights.resources.insights_empty_nodata_text
import app.velor.feature.insights.resources.insights_empty_nodata_title
import app.velor.feature.insights.resources.insights_empty_nospending_text
import app.velor.feature.insights.resources.insights_empty_nospending_title
import app.velor.feature.insights.resources.insights_empty_other_text
import app.velor.feature.insights.resources.insights_empty_other_title
import app.velor.feature.insights.resources.insights_error_text
import app.velor.feature.insights.resources.insights_error_title
import app.velor.feature.insights.resources.insights_filters
import app.velor.feature.insights.resources.insights_filters_active
import app.velor.feature.insights.resources.insights_flow_chart
import app.velor.feature.insights.resources.insights_flow_chart_hidden
import app.velor.feature.insights.resources.insights_flow_empty_text
import app.velor.feature.insights.resources.insights_flow_empty_title
import app.velor.feature.insights.resources.insights_flow_left
import app.velor.feature.insights.resources.insights_flow_left_description
import app.velor.feature.insights.resources.insights_flow_left_title
import app.velor.feature.insights.resources.insights_flow_month
import app.velor.feature.insights.resources.insights_flow_note
import app.velor.feature.insights.resources.insights_flow_note_pending
import app.velor.feature.insights.resources.insights_flow_short
import app.velor.feature.insights.resources.insights_flow_three_months
import app.velor.feature.insights.resources.insights_legend_expense
import app.velor.feature.insights.resources.insights_legend_income
import app.velor.feature.insights.resources.insights_other
import app.velor.feature.insights.resources.insights_period_custom
import app.velor.feature.insights.resources.insights_period_description
import app.velor.feature.insights.resources.insights_period_last_month
import app.velor.feature.insights.resources.insights_period_this_month
import app.velor.feature.insights.resources.insights_period_three_months
import app.velor.feature.insights.resources.insights_period_title
import app.velor.feature.insights.resources.insights_period_year
import app.velor.feature.insights.resources.insights_previous_marker
import app.velor.feature.insights.resources.insights_remove_filter
import app.velor.feature.insights.resources.insights_rise
import app.velor.feature.insights.resources.insights_rise_hidden
import app.velor.feature.insights.resources.insights_rise_note
import app.velor.feature.insights.resources.insights_rise_reason
import app.velor.feature.insights.resources.insights_sheet_title
import app.velor.feature.insights.resources.insights_spent
import app.velor.feature.insights.resources.insights_tab_categories
import app.velor.feature.insights.resources.insights_tab_flow
import app.velor.feature.insights.resources.insights_title
import app.velor.feature.insights.resources.insights_what_changed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

private const val SKELETON_ROWS = 5
private const val SKELETON_MONTHS = 3
private const val CATEGORIES_COLUMN_WEIGHT = 1.15f
private val flowChartHeight = VelorTheme.sizing.barHeight * 2
private val flowMonthWidth = VelorTheme.spacing.xxl + VelorTheme.spacing.xl
private val flowPercentWidth = VelorTheme.spacing.xl
private val flowAmountWidth = VelorTheme.spacing.xxl * 2
private val skeletonPeriodWidth = 112.dp
private val skeletonSpentWidth = 128.dp
private val skeletonTotalWidth = 196.dp
private val skeletonDeltaWidth = 44.dp
private val skeletonCompareWidth = 236.dp
private val skeletonChangedWidth = 92.dp
private val skeletonChangeNameWidths = listOf(112.dp, 76.dp)
private val skeletonReasonWidth = 144.dp
private val skeletonAmountWidth = 72.dp
private val skeletonTitleWidth = 92.dp
private val skeletonLegendWidth = 108.dp
private val skeletonFlowLegendWidths = listOf(68.dp, 56.dp)
private val skeletonMonthWidth = 72.dp

@Composable
internal fun InsightsScreen(
    uiState: InsightsUiState,
    uiEvent: Flow<InsightsUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<InsightsIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    onBack: (() -> Unit)? = null,
    categoryPane: @Composable (CategoryInsightNavKey, onSeeCategory: () -> Unit) -> Unit = { _, _ -> },
) {
    UiEventsObserver(uiEvent) {
        when (it) {
            is InsightsUiEvent.NavigateTo -> onNavigate(it.navigationModel)
        }
    }
    val scrollState = rememberScrollState()
    val sideScrollState = rememberScrollState()
    val reselections = LocalTabReselections.current
    LaunchedEffect(reselections, scrollState, sideScrollState) {
        reselections.events.collect {
            if (it != RootTabSlot.ANALYTICS) return@collect
            launch { scrollState.animateScrollTo(0) }
            launch { sideScrollState.animateScrollTo(0) }
        }
    }
    val wide = LocalWindowWidthClass.current == WindowWidthClass.Expanded
    val splitColumns = wide && uiState.status == InsightsStatus.Ready && uiState.data?.empty.let {
        it != null && it != InsightsEmpty.NoData && it != InsightsEmpty.OnlyOtherCurrencies
    }
    ContentContainer(
        modifier = Modifier.fillMaxSize().then(if (splitColumns) Modifier else Modifier.verticalScroll(scrollState)),
        maxWidth = if (wide) VelorTheme.sizing.maxWidthColumns else VelorTheme.sizing.maxWidthContent,
        header = { InsightsHeader(uiState = uiState, onBack = onBack, onExecuteIntent = onExecuteIntent) },
    ) {
        Column(
            modifier = if (splitColumns) {
                Modifier.weight(1f)
            } else {
                Modifier.padding(bottom = VelorTheme.spacing.md)
            },
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
        ) {
            val data = uiState.data
            if (uiState.status == InsightsStatus.Ready && data != null) {
                ActiveFilters(uiState = uiState, data = data, onExecuteIntent = onExecuteIntent)
            }
            if (!wide) {
                SegmentedControl(
                    modifier = Modifier.fillMaxWidth(),
                    options = listOf(
                        stringResource(Res.string.insights_tab_categories),
                        stringResource(Res.string.insights_tab_flow),
                    ),
                    selectedIndex = uiState.tab.ordinal,
                ) { onExecuteIntent(InsightsIntent.SelectTab(InsightsTab.entries[it])) }
            }
            if (uiState.status == InsightsStatus.Ready && data != null && data.hasOtherCurrencies &&
                data.empty != InsightsEmpty.OnlyOtherCurrencies
            ) {
                CurrencyScopeNote(currencyCode = data.currencyCode)
            }
            when {
                uiState.status == InsightsStatus.Error -> EmptyState(
                    title = stringResource(Res.string.insights_error_title),
                    text = stringResource(Res.string.insights_error_text),
                    action = {
                        Button(
                            text = stringResource(UiRes.string.try_again),
                            onClick = { onExecuteIntent(InsightsIntent.Retry) },
                        )
                    },
                )
                uiState.status == InsightsStatus.Loading || data == null -> InsightsSkeleton(uiState.tab, wide)
                else -> {
                    val entry = InsightsEntry(uiState.tab, data.filter)
                    val animateEntry = uiState.animateEntry
                    LaunchedEffect(entry) {
                        if (animateEntry) {
                            withFrameNanos { }
                            onExecuteIntent(InsightsIntent.EntryAnimationShown(entry))
                        }
                    }
                    if (splitColumns) {
                        WideContent(
                            uiState = uiState,
                            data = data,
                            entry = entry,
                            categoriesScrollState = scrollState,
                            sideScrollState = sideScrollState,
                            onExecuteIntent = onExecuteIntent,
                            categoryPane = categoryPane,
                        )
                    } else {
                        key(entry) {
                            if (wide || uiState.tab == InsightsTab.Categories) {
                                CategoriesContent(uiState, data, onExecuteIntent)
                            } else {
                                FlowContent(
                                    data = data,
                                    includePending = uiState.filter.includePending,
                                    animateEntry = animateEntry,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    val data = uiState.data
    if (uiState.filterOpen && data != null) {
        FiltersSheet(uiState = uiState, data = data, onExecuteIntent = onExecuteIntent)
    }
}

@Composable
private fun showsPeriod(tab: InsightsTab) =
    tab == InsightsTab.Categories || LocalWindowWidthClass.current == WindowWidthClass.Expanded

@Composable
private fun InsightsHeader(
    uiState: InsightsUiState,
    onBack: (() -> Unit)?,
    onExecuteIntent: (Intent<InsightsIntentReceiver>) -> Unit,
) {
    val data = uiState.data
    val showPeriod = showsPeriod(uiState.tab)
    val enabled = uiState.status == InsightsStatus.Ready && data != null
    val loading = !enabled && uiState.status != InsightsStatus.Error
    val filtersLabel = if (uiState.activeFilterCount == 0) {
        stringResource(Res.string.insights_filters)
    } else {
        stringResource(Res.string.insights_filters_active, uiState.activeFilterCount)
    }
    ScreenHeader(
        title = stringResource(Res.string.insights_title),
        onBack = onBack,
        besideTitle = if (enabled && showPeriod) {
            {
                val label = periodLabel(uiState.filter.period, data.range)
                CalendarButton(
                    label = label,
                    description = stringResource(Res.string.insights_period_description, label),
                    onClick = { onExecuteIntent(InsightsIntent.OpenFilters) },
                )
            }
        } else if (loading && showPeriod) {
            {
                SkeletonBox(
                    width = skeletonPeriodWidth,
                    height = VelorTheme.sizing.controlSm,
                    shape = RoundedCornerShape(VelorTheme.radius.medium),
                )
            }
        } else {
            null
        },
        actions = {
            if (loading) {
                SkeletonSquare(size = VelorTheme.sizing.controlMd, cornerRadius = VelorTheme.radius.large)
            }
            if (enabled) {
                Box {
                    IconButton(
                        modifier = Modifier.semantics { contentDescription = filtersLabel },
                        onClick = { onExecuteIntent(InsightsIntent.OpenFilters) },
                    ) {
                        Icon(
                            painter = painterResource(DesignSystemRes.drawable.ic_filter),
                            contentDescription = null,
                        )
                    }
                    if (uiState.activeFilterCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = VelorTheme.spacing.xxs, y = -VelorTheme.spacing.xxs)
                                .defaultMinSize(
                                    minWidth = VelorTheme.sizing.iconMd,
                                    minHeight = VelorTheme.sizing.iconMd,
                                )
                                .background(VelorTheme.colors.expense, CircleShape)
                                .clearAndSetSemantics { },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = uiState.activeFilterCount.toString(),
                                variant = TextVariant.MonoSmall,
                                color = VelorTheme.colors.surface,
                            )
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun ActiveFilters(
    uiState: InsightsUiState,
    data: InsightsData,
    onExecuteIntent: (Intent<InsightsIntentReceiver>) -> Unit,
) {
    val filter = uiState.filter
    val accounts = data.accounts.filter { it.id in filter.accountIds }
    if (accounts.isEmpty() && !filter.includePending) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        accounts.forEach { account ->
            RemovableChip(
                text = account.sigla,
                removeLabel = stringResource(Res.string.insights_remove_filter, account.name),
                onRemove = { onExecuteIntent(InsightsIntent.ToggleAccount(account.id)) },
            )
        }
        if (filter.includePending) {
            val label = stringResource(Res.string.insights_consider_pending)
            RemovableChip(
                text = label,
                removeLabel = stringResource(Res.string.insights_remove_filter, label),
                onRemove = { onExecuteIntent(InsightsIntent.SetIncludePending(false)) },
            )
        }
    }
}

@Composable
private fun WideContent(
    uiState: InsightsUiState,
    data: InsightsData,
    entry: InsightsEntry,
    categoriesScrollState: ScrollState,
    sideScrollState: ScrollState,
    onExecuteIntent: (Intent<InsightsIntentReceiver>) -> Unit,
    categoryPane: @Composable (CategoryInsightNavKey, onSeeCategory: () -> Unit) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.lg)) {
        Column(
            modifier = Modifier
                .weight(CATEGORIES_COLUMN_WEIGHT)
                .fillMaxHeight()
                .semantics { isTraversalGroup = true }
                .verticalScroll(categoriesScrollState)
                .padding(bottom = VelorTheme.spacing.md),
        ) {
            key(entry) {
                CategoriesContent(uiState, data, onExecuteIntent, selectedId = uiState.shownCategoryId)
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .semantics { isTraversalGroup = true }
                .verticalScroll(sideScrollState)
                .padding(bottom = VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.lg),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
                Text(
                    modifier = Modifier.semantics { heading() },
                    text = stringResource(Res.string.insights_flow_three_months),
                    variant = TextVariant.Kicker,
                )
                key(entry) {
                    FlowContent(
                        data = data,
                        includePending = uiState.filter.includePending,
                        animateEntry = uiState.animateEntry,
                    )
                }
            }
            val shownId = uiState.shownCategoryId
            val shownKey = uiState.shownCategoryKey
            if (shownId != null && shownKey != null) {
                categoryPane(shownKey) { onExecuteIntent(InsightsIntent.OpenCategory(shownId)) }
            }
        }
    }
}

@Composable
private fun CategoriesContent(
    uiState: InsightsUiState,
    data: InsightsData,
    onExecuteIntent: (Intent<InsightsIntentReceiver>) -> Unit,
    selectedId: String? = null,
) {
    val openCategory: (String) -> Unit = {
        onExecuteIntent(
            if (selectedId == null) InsightsIntent.OpenCategory(it) else InsightsIntent.SelectCategory(it),
        )
    }
    val hidden = LocalPrivacy.current
    if (data.empty == InsightsEmpty.OnlyOtherCurrencies) {
        OnlyOtherCurrenciesState(data.currencyCode)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
            Text(
                text = stringResource(
                    Res.string.insights_spent,
                    periodLabel(uiState.filter.period, data.range),
                ),
                variant = TextVariant.Kicker,
            )
            val variationLabel = if (data.hasPrevious) data.variation.label() else null
            if (variationLabel == null) {
                MoneyText(cents = data.totalCents, currencyCode = data.currencyCode, variant = TextVariant.AmountLarge)
            } else {
                ValueWithDelta(
                    value = {
                        MoneyText(
                            cents = data.totalCents,
                            currencyCode = data.currencyCode,
                            variant = TextVariant.AmountLarge,
                        )
                    },
                    delta = {
                        DeltaLabel(
                            text = variationLabel,
                            trend = data.variation.trend(),
                            description = data.variation.description(data.previousRange),
                        )
                    },
                )
            }
            Text(text = compareText(data), variant = TextVariant.Caption, color = VelorTheme.colors.muted)
            if (data.afterTodayCents > 0L) {
                Text(
                    text = if (hidden) {
                        stringResource(Res.string.insights_after_today_hidden)
                    } else {
                        stringResource(
                            Res.string.insights_after_today,
                            formatMoney(data.afterTodayCents, data.currencyCode),
                        )
                    },
                    variant = TextVariant.Caption,
                    color = VelorTheme.colors.muted,
                )
            }
        }
        when (data.empty) {
            InsightsEmpty.None -> {
                if (data.hasPrevious && (data.rise != null || data.drop != null)) {
                    WhatChanged(
                        rise = data.rise,
                        drop = data.drop,
                        hidden = hidden,
                        currencyCode = data.currencyCode,
                        onOpenCategory = openCategory,
                    )
                }
                Column(modifier = if (selectedId == null) Modifier else Modifier.selectableGroup()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(bottom = VelorTheme.spacing.xxs),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            modifier = Modifier.semantics { heading() },
                            text = stringResource(Res.string.insights_by_category),
                            variant = TextVariant.Kicker,
                        )
                        if (!hidden && data.hasPrevious && data.ranking.any { it.previousFraction != null }) {
                            PreviousMarkerLegend()
                        }
                    }
                    data.ranking.forEach { item ->
                        RankingBar(
                            name = item.name ?: stringResource(Res.string.insights_other),
                            valueCents = item.cents,
                            currencyCode = data.currencyCode,
                            percentLabel = "${item.percent}%",
                            fraction = item.fraction,
                            previousFraction = item.previousFraction,
                            delta = if (data.hasPrevious) item.variation.label() else null,
                            deltaTrend = item.variation.trend(),
                            deltaDescription = item.variation.description(data.previousRange),
                            icon = { CategoryBadge(icon = item.icon, selected = item.id == selectedId) },
                            animateEntry = uiState.animateEntry,
                            selected = selectedId?.let { it == item.id },
                            onClick = { openCategory(item.id) },
                        )
                    }
                }
            }
            InsightsEmpty.NoData -> EmptyState(
                title = stringResource(Res.string.insights_empty_nodata_title),
                text = stringResource(Res.string.insights_empty_nodata_text),
            )
            InsightsEmpty.NoSpending -> EmptyState(
                title = stringResource(Res.string.insights_empty_nospending_title),
                text = stringResource(Res.string.insights_empty_nospending_text),
            )
            InsightsEmpty.OnlyOtherCurrencies -> Unit
            InsightsEmpty.OnlyIncome -> EmptyState(
                title = stringResource(Res.string.insights_empty_income_title),
                text = stringResource(Res.string.insights_empty_income_text),
            )
        }
    }
}

@Composable
private fun OnlyOtherCurrenciesState(currencyCode: String) {
    val symbol = currencySymbol(currencyCode)
    EmptyState(
        title = stringResource(Res.string.insights_empty_other_title, symbol),
        text = stringResource(Res.string.insights_empty_other_text, symbol),
    )
}

@Composable
private fun WhatChanged(
    rise: Highlight?,
    drop: Highlight?,
    hidden: Boolean,
    currencyCode: String,
    onOpenCategory: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        Text(
            modifier = Modifier.semantics { heading() },
            text = stringResource(Res.string.insights_what_changed),
            variant = TextVariant.Kicker,
        )
        val fallback = stringResource(Res.string.insights_other)
        if (rise != null) {
            val name = rise.name ?: fallback
            val headline = if (hidden) {
                stringResource(Res.string.insights_rise_hidden, name)
            } else {
                stringResource(Res.string.insights_rise, name, formatMoney(rise.deltaCents, currencyCode))
            }
            ChangeRow(
                name = name,
                delta = formatMoney(rise.deltaCents, currencyCode),
                trend = DeltaTrend.Up,
                icon = { ChangeIcon(rise.icon) },
                reason = stringResource(Res.string.insights_rise_reason),
                description = "$headline ${stringResource(Res.string.insights_rise_note)}",
                onClick = { onOpenCategory(rise.id) },
            )
        }
        if (drop != null) {
            val name = drop.name ?: fallback
            val headline = if (hidden) {
                stringResource(Res.string.insights_drop_hidden, name)
            } else {
                stringResource(Res.string.insights_drop, name, formatMoney(drop.deltaCents, currencyCode))
            }
            ChangeRow(
                name = name,
                delta = formatMoney(drop.deltaCents, currencyCode),
                trend = DeltaTrend.Down,
                icon = { ChangeIcon(drop.icon) },
                reason = stringResource(Res.string.insights_drop_reason),
                description = "$headline ${stringResource(Res.string.insights_drop_note)}",
                onClick = { onOpenCategory(drop.id) },
            )
        }
    }
}

@Composable
private fun ChangeIcon(icon: CategoryIcon) {
    Icon(
        modifier = Modifier.size(VelorTheme.sizing.iconSm),
        painter = painterResource(icon.drawable()),
        contentDescription = null,
        tint = VelorTheme.colors.ink,
    )
}

@Composable
private fun PreviousMarkerLegend() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(VelorTheme.stroke.regular)
                .height(VelorTheme.spacing.sm)
                .background(VelorTheme.colors.ink, RoundedCornerShape(VelorTheme.radius.tiny)),
        )
        Text(text = stringResource(Res.string.insights_previous_marker), variant = TextVariant.Caption)
    }
}

@Composable
private fun FlowContent(data: InsightsData, includePending: Boolean, animateEntry: Boolean) {
    if (data.empty == InsightsEmpty.OnlyOtherCurrencies) {
        OnlyOtherCurrenciesState(data.currencyCode)
        return
    }
    if (data.flowEmpty) {
        EmptyState(
            title = stringResource(
                if (data.empty == InsightsEmpty.NoData) {
                    Res.string.insights_empty_nodata_title
                } else {
                    Res.string.insights_flow_empty_title
                },
            ),
            text = stringResource(
                if (data.empty == InsightsEmpty.NoData) {
                    Res.string.insights_empty_nodata_text
                } else {
                    Res.string.insights_flow_empty_text
                },
            ),
        )
        return
    }
    val colors = VelorTheme.colors
    val hidden = LocalPrivacy.current
    val leftLabel = stringResource(Res.string.insights_flow_left)
    val shortLabel = stringResource(Res.string.insights_flow_short)
    val chartDescription = if (hidden) {
        stringResource(Res.string.insights_flow_chart_hidden)
    } else {
        stringResource(
            Res.string.insights_flow_chart,
            data.flow.map { bar ->
                stringResource(
                    Res.string.insights_flow_month,
                    fullMonthName(bar.month.month.ordinal + 1),
                    formatMoney(bar.incomeCents, data.currencyCode),
                    formatMoney(bar.expenseCents, data.currencyCode),
                    if (bar.leftoverCents >= 0L) leftLabel else shortLabel,
                    formatMoney(abs(bar.leftoverCents), data.currencyCode),
                )
            }.joinToString(" "),
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
        Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
            Legend(color = colors.flowIncome, text = stringResource(Res.string.insights_legend_income))
            Legend(color = colors.flowExpense, text = stringResource(Res.string.insights_legend_expense))
        }
        BarChart(
            groups = data.flow.map {
                BarGroup(
                    label = shortMonthName(it.month.month.ordinal + 1),
                    bars = listOf(
                        Bar(it.incomeFraction, colors.flowIncome),
                        Bar(it.expenseFraction, colors.flowExpense),
                    ),
                )
            },
            height = flowChartHeight,
            contentDescription = chartDescription,
            animateEntry = animateEntry,
        )
        Column {
            Text(
                modifier = Modifier.padding(bottom = VelorTheme.spacing.xxs).semantics { heading() },
                text = stringResource(Res.string.insights_flow_left_title),
                variant = TextVariant.Kicker,
            )
            data.flow.forEach { bar ->
                FlowMonthRow(
                    bar = bar,
                    currencyCode = data.currencyCode,
                    shortLabel = shortLabel,
                    animateEntry = animateEntry,
                )
            }
        }
        Text(
            text = if (includePending) {
                stringResource(Res.string.insights_flow_note_pending, dayMonthText(data.today.yearMonth.lastDay))
            } else {
                stringResource(Res.string.insights_flow_note, dayMonthText(data.today))
            },
            variant = TextVariant.Caption,
            color = colors.muted,
        )
    }
}

@Composable
private fun Legend(color: Color, text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(VelorTheme.spacing.xs).background(color, RoundedCornerShape(VelorTheme.radius.tiny)))
        Text(text = text, variant = TextVariant.BodySmall)
    }
}

@Composable
private fun FlowMonthRow(bar: FlowBar, currencyCode: String, shortLabel: String, animateEntry: Boolean) {
    val hidden = LocalPrivacy.current
    val percent = bar.leftoverPercent.takeUnless { hidden }
    val description = percent?.let { stringResource(Res.string.insights_flow_left_description, "$it%") }
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = VelorTheme.spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                modifier = Modifier.widthIn(min = flowMonthWidth),
                text = fullMonthName(bar.month.month.ordinal + 1),
                variant = TextVariant.BodyMedium,
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(if (description == null) Modifier.clearAndSetSemantics {} else Modifier),
            ) {
                ProgressLine(
                    fraction = if (hidden) 0f else bar.leftoverFraction,
                    thickness = ProgressThickness.Regular,
                    color = VelorTheme.colors.flowIncome,
                    description = description,
                    animateEntry = animateEntry && !hidden,
                )
            }
            Text(
                modifier = Modifier.widthIn(min = flowPercentWidth).clearAndSetSemantics {},
                text = percent?.let { "$it%" }.orEmpty(),
                variant = TextVariant.MonoSmall,
                color = VelorTheme.colors.muted,
                textAlign = TextAlign.End,
            )
            Column(
                modifier = Modifier.widthIn(min = flowAmountWidth),
                horizontalAlignment = Alignment.End,
            ) {
                if (bar.leftoverCents < 0L) {
                    Text(text = shortLabel, variant = TextVariant.BodySmall, color = VelorTheme.colors.muted)
                }
                MoneyText(
                    cents = abs(bar.leftoverCents),
                    currencyCode = currencyCode,
                    type = if (bar.leftoverCents >= 0L) MoneyType.Income else MoneyType.Neutral,
                    variant = TextVariant.AmountSmall,
                )
            }
        }
        Divider()
    }
}

@Composable
private fun InsightsSkeleton(tab: InsightsTab, wide: Boolean) {
    Skeleton(
        loading = true,
        placeholder = {
            when {
                wide -> Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.lg)) {
                    Box(modifier = Modifier.weight(CATEGORIES_COLUMN_WEIGHT)) { CategoriesSkeleton() }
                    Box(modifier = Modifier.weight(1f)) { FlowSkeleton() }
                }
                tab == InsightsTab.Categories -> CategoriesSkeleton()
                else -> FlowSkeleton()
            }
        },
        content = {},
    )
}

@Composable
private fun CategoriesSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            SkeletonBox(width = skeletonSpentWidth, height = VelorTheme.spacing.sm)
            Row(
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                verticalAlignment = Alignment.Bottom,
            ) {
                SkeletonBox(width = skeletonTotalWidth, height = VelorTheme.spacing.xl)
                SkeletonBox(width = skeletonDeltaWidth, height = VelorTheme.spacing.sm)
            }
            SkeletonBox(width = skeletonCompareWidth, height = VelorTheme.spacing.sm)
        }
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            SkeletonBox(width = skeletonChangedWidth, height = VelorTheme.spacing.sm)
            skeletonChangeNameWidths.forEach { ChangeSkeleton(nameWidth = it) }
        }
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = VelorTheme.spacing.xxs),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SkeletonBox(width = skeletonTitleWidth, height = VelorTheme.spacing.sm)
                SkeletonBox(width = skeletonLegendWidth, height = VelorTheme.spacing.sm)
            }
            repeat(SKELETON_ROWS) { RankingBarSkeleton(index = it, withIcon = true, withDelta = true) }
        }
    }
}

@Composable
private fun ChangeSkeleton(nameWidth: Dp) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(VelorTheme.stroke.hairline, VelorTheme.colors.line, RoundedCornerShape(VelorTheme.radius.large))
            .padding(VelorTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        SkeletonSquare(size = VelorTheme.sizing.controlXs, cornerRadius = VelorTheme.radius.small)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            SkeletonBox(width = nameWidth, height = VelorTheme.spacing.sm)
            SkeletonBox(width = skeletonReasonWidth, height = VelorTheme.spacing.sm)
        }
        SkeletonBox(width = skeletonAmountWidth, height = VelorTheme.spacing.sm)
    }
}

@Composable
private fun FlowSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
        Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
            skeletonFlowLegendWidths.forEach { SkeletonBox(width = it, height = VelorTheme.spacing.sm) }
        }
        BarChartSkeleton(groups = SKELETON_MONTHS, barsPerGroup = 2, height = flowChartHeight)
        Column {
            SkeletonBox(
                modifier = Modifier.padding(top = VelorTheme.spacing.xxs / 2, bottom = VelorTheme.spacing.xxs),
                width = skeletonChangedWidth,
                height = VelorTheme.spacing.sm,
            )
            repeat(SKELETON_MONTHS) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = VelorTheme.spacing.sm)
                            .height(VelorTheme.spacing.md + VelorTheme.spacing.xxs),
                        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.width(flowMonthWidth)) {
                            SkeletonBox(width = skeletonMonthWidth, height = VelorTheme.spacing.sm)
                        }
                        SkeletonBox(modifier = Modifier.weight(1f), height = VelorTheme.spacing.xs)
                        Spacer(modifier = Modifier.width(flowPercentWidth))
                        Box(modifier = Modifier.width(flowAmountWidth), contentAlignment = Alignment.CenterEnd) {
                            SkeletonBox(width = skeletonAmountWidth, height = VelorTheme.spacing.md)
                        }
                    }
                    Divider()
                }
            }
        }
        SkeletonBox(width = skeletonCompareWidth, height = VelorTheme.spacing.sm)
    }
}

@Composable
private fun FiltersSheet(
    uiState: InsightsUiState,
    data: InsightsData,
    onExecuteIntent: (Intent<InsightsIntentReceiver>) -> Unit,
) {
    val filter = uiState.filter
    var pickingRange by remember { mutableStateOf(false) }
    AdaptiveSheet(
        title = stringResource(Res.string.insights_sheet_title),
        onDismiss = { onExecuteIntent(InsightsIntent.CloseFilters) },
        actions = {
            Button(
                modifier = Modifier.weight(1f),
                text = stringResource(Res.string.insights_clear),
                variant = ButtonVariant.Secondary,
                onClick = { onExecuteIntent(InsightsIntent.ClearFilters) },
            )
            Button(
                modifier = Modifier.weight(1f),
                text = stringResource(Res.string.insights_apply),
                onClick = { onExecuteIntent(InsightsIntent.CloseFilters) },
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
            if (showsPeriod(uiState.tab)) {
                Text(text = stringResource(Res.string.insights_period_title), variant = TextVariant.Kicker)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                ) {
                    periodOptions().forEach { (period, label) ->
                        Chip(
                            text = label,
                            selected = filter.period == period,
                            onClick = { onExecuteIntent(InsightsIntent.SelectPeriod(period)) },
                        )
                    }
                }
                val custom = filter.customRange
                if (filter.period == InsightsPeriod.CUSTOM && custom != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                        DateField(
                            modifier = Modifier.weight(1f),
                            label = stringResource(Res.string.insights_custom_from),
                            date = data.range.start,
                            onClick = { pickingRange = true },
                        )
                        DateField(
                            modifier = Modifier.weight(1f),
                            label = stringResource(Res.string.insights_custom_to),
                            date = data.range.end,
                            onClick = { pickingRange = true },
                        )
                    }
                }
            }
            if (data.accounts.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = stringResource(Res.string.insights_accounts_title), variant = TextVariant.Kicker)
                    if (filter.accountIds.isNotEmpty()) {
                        Button(
                            text = stringResource(Res.string.insights_accounts_all),
                            variant = ButtonVariant.Ghost,
                            onClick = { onExecuteIntent(InsightsIntent.ClearAccounts) },
                        )
                    }
                }
                Column {
                    data.accounts.forEach { account ->
                        AccountOption(
                            account = account,
                            selected = account.id in filter.accountIds,
                            onToggle = { onExecuteIntent(InsightsIntent.ToggleAccount(account.id)) },
                        )
                    }
                }
            }
            Text(text = stringResource(Res.string.insights_consider_title), variant = TextVariant.Kicker)
            SegmentedControl(
                modifier = Modifier.fillMaxWidth(),
                options = listOf(
                    stringResource(Res.string.insights_consider_confirmed),
                    stringResource(Res.string.insights_consider_pending),
                ),
                selectedIndex = if (filter.includePending) 1 else 0,
            ) { onExecuteIntent(InsightsIntent.SetIncludePending(it == 1)) }
        }
    }
    if (pickingRange) {
        DateRangeDialog(
            start = data.range.start,
            end = data.range.end,
            maxDate = data.today,
            onConfirm = { start, end ->
                onExecuteIntent(InsightsIntent.SetCustomRange(start, end))
                pickingRange = false
            },
            onDismiss = { pickingRange = false },
        )
    }
}

@Composable
private fun periodOptions(): List<Pair<InsightsPeriod, String>> = listOf(
    InsightsPeriod.THIS_MONTH to stringResource(Res.string.insights_period_this_month),
    InsightsPeriod.LAST_MONTH to stringResource(Res.string.insights_period_last_month),
    InsightsPeriod.LAST_THREE_MONTHS to stringResource(Res.string.insights_period_three_months),
    InsightsPeriod.THIS_YEAR to stringResource(Res.string.insights_period_year),
    InsightsPeriod.CUSTOM to stringResource(Res.string.insights_period_custom),
)

@Composable
private fun DateField(modifier: Modifier, label: String, date: LocalDate, onClick: () -> Unit) {
    val shape = RoundedCornerShape(VelorTheme.radius.medium)
    Column(
        modifier = modifier
            .defaultMinSize(minHeight = VelorTheme.sizing.controlLg)
            .clip(shape)
            .border(BorderStroke(VelorTheme.stroke.hairline, VelorTheme.colors.line), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = VelorTheme.spacing.sm, vertical = VelorTheme.spacing.xs),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = label, variant = TextVariant.Kicker)
        Text(text = dayMonthYearText(date), variant = TextVariant.MonoCaption)
    }
}

@Composable
private fun AccountOption(account: InsightsAccount, selected: Boolean, onToggle: () -> Unit) {
    val colors = VelorTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = VelorTheme.sizing.controlMd)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(vertical = VelorTheme.spacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Sigla(text = account.sigla, size = SiglaSize.Small)
        Text(modifier = Modifier.weight(1f), text = account.name, variant = TextVariant.Body, maxLines = 1)
        Checkbox(
            checked = selected,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(
                checkedColor = colors.primary,
                checkmarkColor = colors.onPrimary,
                uncheckedColor = colors.muted,
            ),
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        InsightsScreen(uiState = InsightsUiState())
    }
}

@Composable
@PreviewLightDark
private fun FlowLoadingPreview() {
    VelorTheme {
        InsightsScreen(uiState = InsightsUiState(tab = InsightsTab.Flow))
    }
}
