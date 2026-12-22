package app.velor.core.domain.finance.model

enum class SeriesKind(val intervalMonths: Int?) {
    INSTALLMENT(null),
    MONTHLY(1),
    YEARLY(12),
    ;

    val isRecurring get() = intervalMonths != null
}
