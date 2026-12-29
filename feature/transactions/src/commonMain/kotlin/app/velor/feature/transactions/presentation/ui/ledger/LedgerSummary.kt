package app.velor.feature.transactions.presentation.ui.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import app.velor.core.designsystem.component.card.AmountPair
import app.velor.core.designsystem.component.currency.CurrencyScopeNote
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.monthInSentence
import app.velor.core.domain.finance.rule.StatementFilter
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerContent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.SearchSummary
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.ledger_expense
import app.velor.feature.transactions.resources.ledger_forecast
import app.velor.feature.transactions.resources.ledger_result
import app.velor.feature.transactions.resources.ledger_search_count
import app.velor.feature.transactions.resources.ledger_until_end_of
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LedgerSummary(content: LedgerContent, filter: StatementFilter, searching: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
        if (!searching) MonthSummary(content)
        if (content.hasOtherCurrencies) CurrencyScopeNote(currencyCode = content.currencyCode)
        val results = content.searchSummary
        if (results != null) {
            SearchCount(summary = results, currencyCode = content.currencyCode)
        } else if (!content.monthWide && !content.showsResults) {
            listScopeText(filter, content.today)?.let {
                Text(text = it, variant = TextVariant.Caption, color = VelorTheme.colors.muted)
            }
        }
    }
}

@Composable
private fun MonthSummary(content: LedgerContent) {
    AmountPair(
        startLabel = stringResource(Res.string.ledger_expense),
        startCents = content.expenseCents,
        endLabel = stringResource(Res.string.ledger_result),
        endCents = content.resultCents,
        currencyCode = content.currencyCode,
        endNote = if (content.hasForecast) {
            {
                Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                    Text(
                        text = stringResource(Res.string.ledger_forecast),
                        variant = TextVariant.Caption,
                        maxLines = 1,
                    )
                    MoneyText(
                        cents = content.forecastResultCents,
                        currencyCode = content.currencyCode,
                        type = MoneyType.Muted,
                        variant = TextVariant.MonoCaption,
                    )
                }
            }
        } else {
            null
        },
    )
}

@Composable
private fun SearchCount(summary: SearchSummary, currencyCode: String) {
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = pluralStringResource(Res.plurals.ledger_search_count, summary.count, summary.count),
            variant = TextVariant.BodySmall,
            color = VelorTheme.colors.muted,
        )
        summary.totalCents?.let {
            MoneyText(
                cents = it,
                currencyCode = currencyCode,
                variant = TextVariant.AmountSmall,
                showSign = true,
            )
        }
    }
}

@Composable
private fun listScopeText(filter: StatementFilter, today: LocalDate): String? =
    if (filter == StatementFilter.TO_RESOLVE) {
        stringResource(Res.string.ledger_until_end_of, monthInSentence(today.yearMonth))
    } else {
        null
    }
