package app.velor.feature.insights.presentation.ui.category

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.category.CategoryBadge
import app.velor.core.designsystem.component.chart.Bar
import app.velor.core.designsystem.component.chart.BarChart
import app.velor.core.designsystem.component.chart.BarGroup
import app.velor.core.designsystem.component.chart.ReferenceLegend
import app.velor.core.designsystem.component.currency.CurrencyScopeNote
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.header.DetailHeader
import app.velor.core.designsystem.component.ledger.CategoryEntryRow
import app.velor.core.designsystem.component.list.SectionHeader
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.skeleton.BarChartSkeleton
import app.velor.core.designsystem.component.skeleton.DetailHeaderSkeleton
import app.velor.core.designsystem.component.skeleton.SectionHeaderSkeleton
import app.velor.core.designsystem.component.skeleton.Skeleton
import app.velor.core.designsystem.component.skeleton.SkeletonBox
import app.velor.core.designsystem.component.skeleton.SkeletonLine
import app.velor.core.designsystem.component.skeleton.SkeletonSquare
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.designsystem.resources.ic_edit
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.dayMonthYearText
import app.velor.core.designsystem.util.formatMoney
import app.velor.core.designsystem.util.fullMonthName
import app.velor.core.designsystem.util.monthInSentence
import app.velor.core.designsystem.util.shortMonthLabel
import app.velor.core.designsystem.util.shortMonthName
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.resources.Res as UiRes
import app.velor.core.ui.resources.try_again
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.insights.presentation.ui.category.viewmodel.CategoryInsightIntent
import app.velor.feature.insights.presentation.ui.category.viewmodel.CategoryInsightIntentReceiver
import app.velor.feature.insights.presentation.ui.category.viewmodel.CategoryInsightStatus
import app.velor.feature.insights.presentation.ui.category.viewmodel.CategoryInsightUiEvent
import app.velor.feature.insights.presentation.ui.category.viewmodel.CategoryInsightUiState
import app.velor.feature.insights.resources.Res
import app.velor.feature.insights.resources.insights_category_average
import app.velor.feature.insights.resources.insights_category_average_hidden
import app.velor.feature.insights.resources.insights_category_chart
import app.velor.feature.insights.resources.insights_category_chart_hidden
import app.velor.feature.insights.resources.insights_category_chart_month
import app.velor.feature.insights.resources.insights_category_edit
import app.velor.feature.insights.resources.insights_category_entries
import app.velor.feature.insights.resources.insights_category_entries_empty
import app.velor.feature.insights.resources.insights_category_filter_pending
import app.velor.feature.insights.resources.insights_category_filters
import app.velor.feature.insights.resources.insights_category_last_six
import app.velor.feature.insights.resources.insights_category_six_until
import app.velor.feature.insights.resources.insights_category_not_found_text
import app.velor.feature.insights.resources.insights_category_not_found_title
import app.velor.feature.insights.resources.insights_category_open_month
import app.velor.feature.insights.resources.insights_category_open_month_pending
import app.velor.feature.insights.resources.insights_category_share
import app.velor.feature.insights.resources.insights_category_share_small
import app.velor.feature.insights.resources.insights_category_spent
import app.velor.feature.insights.resources.insights_category_spent_range
import app.velor.feature.insights.resources.insights_category_title
import app.velor.feature.insights.resources.insights_error_text
import app.velor.feature.insights.resources.insights_error_title
import app.velor.feature.insights.resources.insights_see_category
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val SKELETON_MONTHS = 6
private val chartTitleWidth = 112.dp
private val legendWidth = 88.dp
private val entriesTitleWidth = 96.dp
private val entryAmountWidth = 72.dp
private val entryFractions = listOf(0.58f, 0.44f, 0.66f, 0.5f)

@Composable
internal fun CategoryInsightScreen(
    uiState: CategoryInsightUiState,
    uiEvent: Flow<CategoryInsightUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<CategoryInsightIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    onBack: () -> Unit = {},
) {
    UiEventsObserver(uiEvent) {
        when (it) {
            is CategoryInsightUiEvent.NavigateTo -> onNavigate(it.navigationModel)
        }
    }
    ContentContainer(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        maxWidth = VelorTheme.sizing.maxWidthContent,
        header = {
            val category = stringResource(Res.string.insights_category_title)
            val month = uiState.range?.takeIf { uiState.wholeMonth }?.end?.let {
                if (it.year == uiState.today?.year) {
                    fullMonthName(it.month.ordinal + 1)
                } else {
                    shortMonthLabel(it.yearMonth, uiState.today?.year)
                }
            }
            DetailHeader(
                title = listOfNotNull(category, month).joinToString(" · "),
                onBack = onBack,
                actions = {
                    if (uiState.status == CategoryInsightStatus.Ready && uiState.editable) {
                        IconButton(onClick = { onExecuteIntent(CategoryInsightIntent.Edit) }) {
                            Icon(
                                painter = painterResource(DesignSystemRes.drawable.ic_edit),
                                contentDescription = stringResource(Res.string.insights_category_edit),
                            )
                        }
                    }
                },
            )
        },
    ) {
        Column(
            modifier = Modifier.padding(bottom = VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
        ) {
            when (uiState.status) {
                CategoryInsightStatus.Error, CategoryInsightStatus.NotFound ->
                    CategoryUnavailable(uiState.status, onExecuteIntent)
                CategoryInsightStatus.Loading -> CategorySkeleton()
                CategoryInsightStatus.Ready -> CategoryContent(uiState, onExecuteIntent)
            }
        }
    }
}

@Composable
private fun CategoryUnavailable(
    status: CategoryInsightStatus,
    onExecuteIntent: (Intent<CategoryInsightIntentReceiver>) -> Unit,
) {
    if (status == CategoryInsightStatus.Error) {
        EmptyState(
            title = stringResource(Res.string.insights_error_title),
            text = stringResource(Res.string.insights_error_text),
            action = {
                Button(
                    text = stringResource(UiRes.string.try_again),
                    onClick = { onExecuteIntent(CategoryInsightIntent.Retry) },
                )
            },
        )
    } else {
        EmptyState(
            title = stringResource(Res.string.insights_category_not_found_title),
            text = stringResource(Res.string.insights_category_not_found_text),
        )
    }
}

@Composable
internal fun CategoryPane(
    uiState: CategoryInsightUiState,
    onExecuteIntent: (Intent<CategoryInsightIntentReceiver>) -> Unit,
    onSeeCategory: () -> Unit,
) {
    when (uiState.status) {
        CategoryInsightStatus.Error, CategoryInsightStatus.NotFound ->
            CategoryUnavailable(uiState.status, onExecuteIntent)
        CategoryInsightStatus.Loading -> Skeleton(loading = true, placeholder = { PaneSkeleton() }, content = {})
        CategoryInsightStatus.Ready -> Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryBadge(icon = uiState.icon)
                Text(
                    modifier = Modifier.weight(1f).semantics { heading() },
                    text = uiState.name,
                    variant = TextVariant.Title,
                    maxLines = 2,
                )
                MoneyText(cents = uiState.cents, currencyCode = uiState.currencyCode, variant = TextVariant.Amount)
            }
            CategoryEntries(uiState, onExecuteIntent, onSeeCategory)
        }
    }
}

@Composable
private fun CategoryContent(
    uiState: CategoryInsightUiState,
    onExecuteIntent: (Intent<CategoryInsightIntentReceiver>) -> Unit,
) {
    val range = uiState.range ?: return
    val hidden = LocalPrivacy.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryBadge(icon = uiState.icon, size = SiglaSize.Large)
        Column {
            Text(text = uiState.name, variant = TextVariant.Title, maxLines = 2)
            if (!hidden) {
                Text(
                    text = if (uiState.percent == 0 && uiState.cents > 0L) {
                        stringResource(Res.string.insights_category_share_small)
                    } else {
                        stringResource(Res.string.insights_category_share, "${uiState.percent}%")
                    },
                    variant = TextVariant.BodySmall,
                    color = VelorTheme.colors.muted,
                )
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
        Text(
            text = if (uiState.wholeMonth) {
                stringResource(
                    Res.string.insights_category_spent,
                    monthInSentence(range.end.yearMonth, showYear = range.end.year != uiState.today?.year),
                )
            } else {
                stringResource(
                    Res.string.insights_category_spent_range,
                    dayMonthYearText(range.start, shortYear = true),
                    dayMonthYearText(uiState.shownEnd ?: range.end, shortYear = true),
                )
            },
            variant = TextVariant.Kicker,
        )
        MoneyText(cents = uiState.cents, currencyCode = uiState.currencyCode, variant = TextVariant.AmountLarge)
        if (uiState.hasOtherCurrencies) CurrencyScopeNote(currencyCode = uiState.currencyCode)
        val filters = uiState.accountLabels + listOfNotNull(
            if (uiState.includePending) stringResource(Res.string.insights_category_filter_pending) else null,
        )
        if (filters.isNotEmpty()) {
            Text(
                text = stringResource(Res.string.insights_category_filters, filters.joinToString()),
                variant = TextVariant.Caption,
                color = VelorTheme.colors.muted,
            )
        }
        if (uiState.monthIsOpen) {
            Text(
                text = if (uiState.includePending) {
                    stringResource(
                        Res.string.insights_category_open_month_pending,
                        uiState.currentMonthLastDay?.day ?: 0,
                    )
                } else {
                    stringResource(Res.string.insights_category_open_month, uiState.today?.day ?: 0)
                },
                variant = TextVariant.Caption,
                color = VelorTheme.colors.muted,
            )
        }
    }
    val shape = RoundedCornerShape(VelorTheme.radius.card)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(VelorTheme.stroke.hairline, VelorTheme.colors.line, shape)
            .padding(VelorTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            val lastMonth = uiState.months.lastOrNull()?.month
            Text(
                text = if (lastMonth == null || lastMonth == uiState.today?.yearMonth) {
                    stringResource(Res.string.insights_category_last_six)
                } else {
                    stringResource(
                        Res.string.insights_category_six_until,
                        shortMonthLabel(lastMonth, uiState.today?.year),
                    )
                },
                variant = TextVariant.Kicker,
            )
            uiState.averageCents?.let { average ->
                ReferenceLegend(
                    text = if (hidden) {
                        stringResource(Res.string.insights_category_average_hidden)
                    } else {
                        stringResource(Res.string.insights_category_average, formatMoney(average, uiState.currencyCode))
                    },
                )
            }
        }
        val description = if (hidden) {
            stringResource(Res.string.insights_category_chart_hidden)
        } else {
            stringResource(
                Res.string.insights_category_chart,
                uiState.months.map {
                    stringResource(
                        Res.string.insights_category_chart_month,
                        fullMonthName(it.month.month.ordinal + 1),
                        formatMoney(it.cents, uiState.currencyCode),
                    )
                }.joinToString(" "),
            )
        }
        val soft = VelorTheme.colors.primary.copy(alpha = SOFT_BAR_ALPHA)
        LaunchedEffect(Unit) {
            if (uiState.animateEntry) {
                withFrameNanos { }
                onExecuteIntent(CategoryInsightIntent.EntryAnimationShown)
            }
        }
        BarChart(
            groups = uiState.months.map { bar ->
                BarGroup(
                    label = shortMonthName(bar.month.month.ordinal + 1),
                    bars = listOf(
                        Bar(
                            bar.fraction,
                            if (bar.month == range.end.yearMonth) VelorTheme.colors.primary else soft,
                        ),
                    ),
                )
            },
            height = VelorTheme.sizing.barHeight,
            contentDescription = description,
            referenceFraction = uiState.averageFraction,
            wideBars = true,
            animateEntry = uiState.animateEntry,
        )
    }
    CategoryEntries(uiState, onExecuteIntent)
}

@Composable
private fun CategoryEntries(
    uiState: CategoryInsightUiState,
    onExecuteIntent: (Intent<CategoryInsightIntentReceiver>) -> Unit,
    onSeeCategory: (() -> Unit)? = null,
) {
    Column {
        if (onSeeCategory != null) {
            SectionHeader(
                title = stringResource(Res.string.insights_category_entries),
                actionLabel = stringResource(Res.string.insights_see_category),
                onAction = onSeeCategory,
            )
        } else {
            Text(
                modifier = Modifier.padding(bottom = VelorTheme.spacing.xxs).semantics { heading() },
                text = stringResource(Res.string.insights_category_entries),
                variant = TextVariant.Kicker,
            )
        }
        if (uiState.entries.isEmpty()) {
            Text(
                modifier = Modifier.padding(vertical = VelorTheme.spacing.md),
                text = stringResource(Res.string.insights_category_entries_empty),
                variant = TextVariant.Body,
            )
        }
        uiState.entries.forEach { entry ->
            CategoryEntryRow(
                entry = entry,
                onClick = { onExecuteIntent(CategoryInsightIntent.OpenEntry(entry.id)) },
            )
        }
    }
}

private const val SOFT_BAR_ALPHA = 0.3f

@Composable
private fun CategorySkeleton() {
    Skeleton(
        loading = true,
        placeholder = {
            Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
                DetailHeaderSkeleton(spacing = VelorTheme.spacing.md)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            VelorTheme.stroke.hairline,
                            VelorTheme.colors.line,
                            RoundedCornerShape(VelorTheme.radius.card),
                        )
                        .padding(VelorTheme.spacing.md),
                    verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SkeletonBox(width = chartTitleWidth, height = VelorTheme.spacing.sm)
                        SkeletonBox(width = legendWidth, height = VelorTheme.spacing.sm)
                    }
                    BarChartSkeleton(groups = SKELETON_MONTHS, height = VelorTheme.sizing.barHeight, wideBars = true)
                }
                EntriesSkeleton()
            }
        },
        content = {},
    )
}

@Composable
private fun PaneSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SkeletonSquare(size = VelorTheme.sizing.controlSm, cornerRadius = VelorTheme.radius.medium)
            Box(modifier = Modifier.weight(1f)) {
                SkeletonBox(width = chartTitleWidth, height = VelorTheme.spacing.md)
            }
            SkeletonBox(width = entryAmountWidth, height = VelorTheme.spacing.md)
        }
        EntriesSkeleton(inPane = true)
    }
}

@Composable
private fun EntriesSkeleton(inPane: Boolean = false) {
    Column {
        if (inPane) {
            SectionHeaderSkeleton(withAction = true)
        } else {
            SkeletonBox(
                modifier = Modifier.padding(bottom = VelorTheme.spacing.xxs),
                width = entriesTitleWidth,
                height = VelorTheme.spacing.sm,
            )
        }
        repeat(entryFractions.size) { EntryRowSkeleton(index = it) }
    }
}

@Composable
private fun EntryRowSkeleton(index: Int) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = VelorTheme.sizing.controlMd)
                .padding(horizontal = VelorTheme.spacing.xxs, vertical = VelorTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            SkeletonBox(width = VelorTheme.sizing.iconSm, height = VelorTheme.spacing.sm)
            Box(modifier = Modifier.weight(1f)) {
                SkeletonLine(height = VelorTheme.spacing.md, widthFraction = entryFractions[index])
            }
            SkeletonBox(width = entryAmountWidth, height = VelorTheme.spacing.md)
        }
        Divider()
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        CategoryInsightScreen(uiState = CategoryInsightUiState())
    }
}
