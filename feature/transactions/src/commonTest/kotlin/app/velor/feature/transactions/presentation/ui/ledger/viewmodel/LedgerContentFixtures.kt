package app.velor.feature.transactions.presentation.ui.ledger.viewmodel

import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

internal val LedgerUiState.loaded: LedgerContent get() = checkNotNull(content)

internal val LedgerViewModel.content: LedgerContent get() = uiState.value.loaded

internal fun testLedgerContent(
    items: List<LedgerListItem> = emptyList(),
    monthWide: Boolean = true,
) = LedgerContent(
    expenseCents = 0L,
    resultCents = 0L,
    forecastResultCents = 0L,
    currencyCode = DEFAULT_CURRENCY_CODE,
    hasOtherCurrencies = false,
    today = LocalDate(2026, 3, 18),
    month = YearMonth(2026, 3),
    items = items,
    monthWide = monthWide,
    scroll = ScrollRequest(1, ScrollTarget.Today),
    showsResults = false,
    searchSummary = null,
)
