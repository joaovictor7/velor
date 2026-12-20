package app.velor.core.domain.model.lastaccess

import kotlinx.datetime.YearMonth

data class LastAccessSnapshot(
    val userId: String,
    val month: YearMonth,
    val today: Int?,
    val entries: List<LastAccessEntry>,
    val spendingShares: List<Int>,
) {
    /** Keeps the day highlighted only when [month] is the month of [current]. */
    fun forMonth(current: YearMonth): LastAccessSnapshot = if (month == current) this else copy(today = null)
}
