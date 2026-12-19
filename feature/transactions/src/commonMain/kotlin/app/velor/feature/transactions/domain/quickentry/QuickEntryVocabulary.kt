package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.DefaultCategory
import kotlinx.datetime.DayOfWeek

data class QuickEntryVocabulary(
    val linkWords: List<String>,
    val articles: List<String>,
    val commonWords: List<String>,
    val today: List<String>,
    val yesterday: List<String>,
    val dayBeforeYesterday: List<String>,
    val dayMarkers: List<String>,
    val weekdays: Map<DayOfWeek, List<String>>,
    val currencyPrefixes: List<String>,
    val amountSuffixes: List<String>,
    val centsSuffixes: List<String>,
    val installmentMarkers: List<String>,
    val installmentValueLinks: List<String>,
    val incomeWords: List<String>,
    val transferWords: List<String>,
    val originMarkers: List<String>,
    val destinationMarkers: List<String>,
    val categoryKeywords: Map<DefaultCategory, List<String>>,
)
