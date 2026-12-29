package app.velor.feature.insights.presentation.ui.tag

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.card.AmountPair
import app.velor.core.designsystem.component.category.CategoryBadge
import app.velor.core.designsystem.component.chart.RankingBar
import app.velor.core.designsystem.component.currency.CurrencyGroupHeader
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.empty.ErrorState
import app.velor.core.designsystem.component.header.DetailHeader
import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.LedgerEntryRow
import app.velor.core.designsystem.component.list.CollapsibleSection
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.skeleton.Skeleton
import app.velor.core.designsystem.component.skeleton.TagReportSkeleton
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.ic_clock
import app.velor.core.designsystem.resources.ic_edit
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.insights.presentation.ui.tag.viewmodel.TagCurrencyBlock
import app.velor.feature.insights.presentation.ui.tag.viewmodel.TagReportIntent
import app.velor.feature.insights.presentation.ui.tag.viewmodel.TagReportIntentReceiver
import app.velor.feature.insights.presentation.ui.tag.viewmodel.TagReportStatus
import app.velor.feature.insights.presentation.ui.tag.viewmodel.TagReportUiEvent
import app.velor.feature.insights.presentation.ui.tag.viewmodel.TagReportUiState
import app.velor.feature.insights.resources.Res
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.feature.insights.resources.insights_other
import app.velor.feature.insights.resources.tag_report_count
import app.velor.feature.insights.resources.tag_report_edit
import app.velor.feature.insights.resources.tag_report_empty_text
import app.velor.feature.insights.resources.tag_report_empty_title
import app.velor.feature.insights.resources.tag_report_entries
import app.velor.feature.insights.resources.tag_report_error_text
import app.velor.feature.insights.resources.tag_report_error_title
import app.velor.feature.insights.resources.tag_report_income
import app.velor.feature.insights.resources.tag_report_income_by_category
import app.velor.feature.insights.resources.tag_report_not_found
import app.velor.feature.insights.resources.tag_report_spent
import app.velor.feature.insights.resources.tag_report_spent_by_category
import app.velor.feature.insights.resources.tag_report_title
import app.velor.feature.insights.resources.tag_report_to_pay
import app.velor.feature.insights.resources.tag_report_to_receive
import app.velor.feature.insights.resources.tag_report_upcoming
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val SUMMARY_KEY = "tag_summary"
private const val ENTRIES_KEY = "tag_entries"
private const val UPCOMING_KEY = "tag_upcoming"
private const val ENTRY_TYPE = "entry"

@Composable
internal fun TagReportScreen(
    uiState: TagReportUiState,
    uiEvent: Flow<TagReportUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<TagReportIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    onBack: () -> Unit = {},
) {
    UiEventsObserver(uiEvent) {
        when (it) {
            is TagReportUiEvent.NavigateTo -> onNavigate(it.navigationModel)
        }
    }
    var showUpcoming by rememberSaveable { mutableStateOf(false) }
    val listed = uiState.status == TagReportStatus.Ready && uiState.count > 0
    AppScaffold(
        topBar = {
            ContentContainer(
                maxWidth = VelorTheme.sizing.maxWidthContent,
                header = {
                    DetailHeader(
                        title = stringResource(Res.string.tag_report_title),
                        onBack = onBack,
                        actions = {
                            if (uiState.status == TagReportStatus.Ready) {
                                IconButton(onClick = { onExecuteIntent(TagReportIntent.Edit) }) {
                                    Icon(
                                        painter = painterResource(DesignSystemRes.drawable.ic_edit),
                                        contentDescription = stringResource(Res.string.tag_report_edit),
                                    )
                                }
                            }
                        },
                    )
                },
            )
        },
    ) {
        ContentContainer(
            modifier = Modifier
                .fillMaxSize()
                .then(if (listed) Modifier else Modifier.verticalScroll(rememberScrollState())),
            maxWidth = VelorTheme.sizing.maxWidthContent,
        ) {
            if (listed) {
                TagReportList(
                    uiState = uiState,
                    showUpcoming = showUpcoming,
                    onShowUpcomingChange = { showUpcoming = it },
                    onExecuteIntent = onExecuteIntent,
                )
            } else {
                Column(
                    modifier = Modifier.padding(bottom = VelorTheme.spacing.md),
                    verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
                ) {
                    when (uiState.status) {
                        TagReportStatus.Error -> ErrorState(
                            title = stringResource(Res.string.tag_report_error_title),
                            text = stringResource(Res.string.tag_report_error_text),
                            onRetry = { onExecuteIntent(TagReportIntent.Retry) },
                        )
                        TagReportStatus.NotFound ->
                            EmptyState(title = stringResource(Res.string.tag_report_not_found))
                        TagReportStatus.Loading -> Skeleton(
                            loading = true,
                            placeholder = { TagReportSkeleton() },
                            content = {},
                        )
                        TagReportStatus.Ready -> {
                            TagTitle(uiState)
                            EmptyState(
                                title = stringResource(Res.string.tag_report_empty_title),
                                text = stringResource(Res.string.tag_report_empty_text),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TagTitle(uiState: TagReportUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
        Text(modifier = Modifier.semantics { heading() }, text = uiState.name, variant = TextVariant.Title)
        if (uiState.count > 0) {
            Text(
                text = pluralStringResource(Res.plurals.tag_report_count, uiState.count, uiState.count),
                variant = TextVariant.BodySmall,
                color = VelorTheme.colors.muted,
            )
        }
    }
}

@Composable
private fun TagReportList(
    uiState: TagReportUiState,
    showUpcoming: Boolean,
    onShowUpcomingChange: (Boolean) -> Unit,
    onExecuteIntent: (Intent<TagReportIntentReceiver>) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = VelorTheme.spacing.md),
    ) {
        item(key = SUMMARY_KEY) {
            Column(
                modifier = Modifier.padding(bottom = VelorTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
            ) {
                TagTitle(uiState)
                uiState.currencies.forEach { block ->
                    CurrencyBlock(block = block, showHeader = uiState.currencies.size > 1)
                }
            }
        }
        item(key = ENTRIES_KEY) {
            Text(
                modifier = Modifier.padding(bottom = VelorTheme.spacing.xxs).semantics { heading() },
                text = stringResource(Res.string.tag_report_entries),
                variant = TextVariant.Kicker,
            )
        }
        items(items = uiState.entries, key = { it.id }, contentType = { ENTRY_TYPE }) {
            TagEntryRow(it, uiState.today, onExecuteIntent)
        }
        if (uiState.upcoming.isNotEmpty()) {
            item(key = UPCOMING_KEY) {
                CollapsibleSection(
                    title = stringResource(Res.string.tag_report_upcoming),
                    count = uiState.upcoming.size,
                    icon = DesignSystemRes.drawable.ic_clock,
                    expanded = showUpcoming,
                    onExpandedChange = onShowUpcomingChange,
                    content = {},
                )
            }
            if (showUpcoming) {
                items(items = uiState.upcoming, key = { it.id }, contentType = { ENTRY_TYPE }) {
                    TagEntryRow(it, uiState.today, onExecuteIntent)
                }
            }
        }
    }
}

@Composable
private fun CurrencyBlock(block: TagCurrencyBlock, showHeader: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
        if (showHeader) CurrencyGroupHeader(currencyCode = block.currencyCode)
        AmountPair(
            startLabel = stringResource(Res.string.tag_report_spent),
            startCents = block.spentCents,
            endLabel = stringResource(Res.string.tag_report_income),
            endCents = block.incomeCents,
            currencyCode = block.currencyCode,
            startNote = openAmountNote(Res.string.tag_report_to_pay, block.toPayCents, block.currencyCode),
            endNote = openAmountNote(Res.string.tag_report_to_receive, block.toReceiveCents, block.currencyCode),
        )
        if (block.categories.isNotEmpty()) {
            Column {
                Text(
                    modifier = Modifier.padding(bottom = VelorTheme.spacing.xxs).semantics { heading() },
                    text = stringResource(
                        if (block.splitType == TransactionType.EXPENSE) {
                            Res.string.tag_report_spent_by_category
                        } else {
                            Res.string.tag_report_income_by_category
                        },
                    ),
                    variant = TextVariant.Kicker,
                )
                block.categories.forEach { share ->
                    RankingBar(
                        name = share.name ?: stringResource(Res.string.insights_other),
                        valueCents = share.cents,
                        currencyCode = block.currencyCode,
                        percentLabel = "${share.percent}%",
                        fraction = share.fraction,
                        icon = { CategoryBadge(icon = share.icon) },
                    )
                }
            }
        }
    }
}

private fun openAmountNote(label: StringResource, cents: Long, currencyCode: String): (@Composable () -> Unit)? {
    if (cents == 0L) return null
    return {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            Text(text = stringResource(label), variant = TextVariant.Caption, color = VelorTheme.colors.muted)
            MoneyText(
                cents = cents,
                currencyCode = currencyCode,
                variant = TextVariant.MonoCaption,
                color = VelorTheme.colors.muted,
            )
        }
    }
}

@Composable
private fun TagEntryRow(
    entry: LedgerEntry,
    today: LocalDate?,
    onExecuteIntent: (Intent<TagReportIntentReceiver>) -> Unit,
) {
    LedgerEntryRow(
        entry = entry,
        showDate = true,
        currentYear = today?.year ?: entry.date.year,
        showPaidMark = false,
        onClick = { onExecuteIntent(TagReportIntent.OpenEntry(entry.id)) },
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        TagReportScreen(
            uiState = TagReportUiState(status = TagReportStatus.Ready, name = "Viagem França 2026"),
        )
    }
}

@Composable
@PreviewLightDark
private fun LoadingPreview() {
    VelorTheme {
        TagReportScreen(uiState = TagReportUiState())
    }
}
