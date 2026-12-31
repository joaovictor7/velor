package app.velor.feature.transactions.presentation.ui.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LocalPinnableContainer
import app.velor.core.designsystem.component.ledger.DayHeader
import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.LedgerEntryRow
import app.velor.core.designsystem.component.ledger.LedgerEntryTableRow
import app.velor.core.designsystem.component.ledger.LedgerTableDayHeader
import app.velor.core.designsystem.component.ledger.enums.LedgerTableLevel
import app.velor.core.designsystem.component.list.CollapsibleSection
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.ic_clock
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.monthInSentence
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.EmptyReason
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerContent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerIntent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerIntentReceiver
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerListItem
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.ledger_empty_expense
import app.velor.feature.transactions.resources.ledger_empty_income
import app.velor.feature.transactions.resources.ledger_empty_month
import app.velor.feature.transactions.resources.ledger_empty_resolved
import app.velor.feature.transactions.resources.ledger_empty_search
import app.velor.feature.transactions.resources.ledger_empty_today
import app.velor.feature.transactions.resources.ledger_group_title
import app.velor.feature.transactions.resources.ledger_upcoming
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes

internal val ledgerSectionSpacing = VelorTheme.spacing.lg

internal fun LazyListScope.ledgerItems(
    level: LedgerTableLevel?,
    modifier: Modifier = Modifier,
    content: LedgerContent,
    selectedId: String?,
    onExecuteIntent: (Intent<LedgerIntentReceiver>) -> Unit,
    onOpenEntry: (String) -> Unit,
) {
    content.items.forEach { item ->
        val contentType = item::class
        when (item) {
            is LedgerListItem.DayHeader -> stickyHeader(key = item.key, contentType = contentType) {
                DayTitle(modifier = modifier, table = level != null, item = item, content = content)
            }
            is LedgerListItem.Entry -> item(key = item.key, contentType = contentType) {
                EntryRow(
                    modifier = modifier.sectionGap(item.endsSection),
                    level = level,
                    entry = item.entry,
                    showDate = false,
                    divider = !item.endsSection,
                    selected = item.entry.id == selectedId,
                    onExecuteIntent = onExecuteIntent,
                    onOpenEntry = onOpenEntry,
                )
            }
            is LedgerListItem.GroupHeader -> stickyHeader(key = item.key, contentType = contentType) {
                GroupTitle(modifier = modifier, table = level != null, item = item, content = content)
            }
            is LedgerListItem.GroupEntry -> item(key = item.key, contentType = contentType) {
                EntryRow(
                    modifier = modifier.sectionGap(item.endsSection),
                    level = level,
                    entry = item.entry,
                    showDate = true,
                    divider = !item.endsSection,
                    selected = item.entry.id == selectedId,
                    onExecuteIntent = onExecuteIntent,
                    onOpenEntry = onOpenEntry,
                )
            }
            is LedgerListItem.FutureHeader -> stickyHeader(key = item.key, contentType = contentType) {
                CompositionLocalProvider(LocalPinnableContainer provides null) {
                    FutureSection(
                        modifier = if (level == null) {
                            modifier.background(VelorTheme.colors.bg)
                        } else {
                            modifier.background(VelorTheme.colors.surface).padding(horizontal = VelorTheme.spacing.md)
                        },
                        item = item,
                        currencyCode = content.currencyCode,
                        onExecuteIntent = onExecuteIntent,
                    )
                }
            }
            LedgerListItem.EmptyToday -> item(key = item.key, contentType = contentType) {
                EmptyLine(
                    text = stringResource(Res.string.ledger_empty_today),
                    modifier = modifier.sectionGap(true),
                    table = level != null,
                )
            }
            is LedgerListItem.Empty -> item(key = item.key, contentType = contentType) {
                EmptyLine(text = emptyText(item.reason), modifier = modifier, table = level != null)
            }
        }
    }
}

@Composable
private fun EntryRow(
    modifier: Modifier,
    level: LedgerTableLevel?,
    entry: LedgerEntry,
    showDate: Boolean,
    divider: Boolean,
    selected: Boolean,
    onExecuteIntent: (Intent<LedgerIntentReceiver>) -> Unit,
    onOpenEntry: (String) -> Unit,
) {
    val onPay = { onExecuteIntent(LedgerIntent.PayEntry(entry.id)) }
    val onMarkPending = { onExecuteIntent(LedgerIntent.MarkEntryPending(entry.id)) }
    val onClick = { onOpenEntry(entry.id) }
    if (level == null) {
        LedgerEntryRow(
            modifier = modifier,
            entry = entry,
            showDate = showDate,
            divider = divider,
            selected = selected,
            onPay = onPay,
            onMarkPending = onMarkPending,
            onClick = onClick,
        )
    } else {
        LedgerEntryTableRow(
            modifier = modifier,
            level = level,
            entry = entry,
            showDate = showDate,
            divider = divider,
            selected = selected,
            onPay = onPay,
            onMarkPending = onMarkPending,
            onClick = onClick,
        )
    }
}

@Composable
private fun DayTitle(modifier: Modifier, table: Boolean, item: LedgerListItem.DayHeader, content: LedgerContent) {
    if (table) {
        LedgerTableDayHeader(
            modifier = modifier,
            date = item.date,
            today = content.today,
            showMonth = !content.monthWide,
            totalCents = item.totalCents,
            currencyCode = content.currencyCode,
            otherTotals = item.otherTotals,
            balanceCents = item.balanceCents,
        )
    } else {
        DayHeader(
            modifier = modifier,
            date = item.date,
            today = content.today,
            showMonth = !content.monthWide,
            totalCents = item.totalCents,
            currencyCode = content.currencyCode,
            otherTotals = item.otherTotals,
            balanceCents = item.balanceCents,
        )
    }
}

@Composable
private fun GroupTitle(modifier: Modifier, table: Boolean, item: LedgerListItem.GroupHeader, content: LedgerContent) {
    val label = stringResource(Res.string.ledger_group_title, monthInSentence(item.purchaseMonth))
    if (table) {
        LedgerTableDayHeader(
            modifier = modifier,
            label = label,
            totalCents = item.totalCents,
            currencyCode = content.currencyCode,
            otherTotals = item.otherTotals,
        )
    } else {
        DayHeader(
            modifier = modifier,
            label = label,
            totalCents = item.totalCents,
            currencyCode = content.currencyCode,
            otherTotals = item.otherTotals,
        )
    }
}

@Composable
private fun FutureSection(
    modifier: Modifier = Modifier,
    item: LedgerListItem.FutureHeader,
    currencyCode: String,
    onExecuteIntent: (Intent<LedgerIntentReceiver>) -> Unit,
) {
    CollapsibleSection(
        modifier = modifier,
        title = stringResource(Res.string.ledger_upcoming),
        count = item.count,
        icon = DesignSystemRes.drawable.ic_clock,
        expanded = item.expanded,
        onExpandedChange = { onExecuteIntent(LedgerIntent.SetFutureExpanded(it)) },
        trailing = item.totalCents?.let { cents ->
            {
                MoneyText(
                    cents = cents,
                    currencyCode = currencyCode,
                    type = MoneyType.Muted,
                    variant = TextVariant.AmountSmall,
                    showSign = true,
                )
            }
        },
        content = {},
    )
}

@Composable
private fun emptyText(reason: EmptyReason): String = stringResource(
    when (reason) {
        EmptyReason.Month -> Res.string.ledger_empty_month
        EmptyReason.NoResults -> Res.string.ledger_empty_search
        EmptyReason.AllResolved -> Res.string.ledger_empty_resolved
        EmptyReason.NoIncome -> Res.string.ledger_empty_income
        EmptyReason.NoExpense -> Res.string.ledger_empty_expense
    },
)

private fun Modifier.sectionGap(endsSection: Boolean): Modifier =
    if (endsSection) padding(bottom = ledgerSectionSpacing) else this

@Composable
private fun EmptyLine(text: String, modifier: Modifier, table: Boolean) {
    Text(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                vertical = VelorTheme.spacing.md,
                horizontal = if (table) VelorTheme.spacing.md else VelorTheme.spacing.xxs,
            ),
        text = text,
        variant = TextVariant.BodySmall,
        color = VelorTheme.colors.muted,
    )
}
