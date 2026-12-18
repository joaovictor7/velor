package app.velor.core.domain.model.lastaccess

data class LastAccessSnapshot(
    val entries: List<LastAccessEntry>,
    val dailySpendingCents: List<Long>,
    val today: Int,
)
