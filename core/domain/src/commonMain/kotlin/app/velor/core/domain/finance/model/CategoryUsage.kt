package app.velor.core.domain.finance.model

data class CategoryUsage(val transactions: Int, val series: Int) {
    val inUse get() = transactions > 0 || series > 0
}
