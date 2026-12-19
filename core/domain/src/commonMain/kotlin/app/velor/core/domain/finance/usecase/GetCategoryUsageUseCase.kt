package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.CategoryUsage
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import kotlinx.coroutines.flow.first

/** How many transactions and series, not deleted, use the category. */
class GetCategoryUsageUseCase(
    private val transactions: FinancialTransactionRepository,
    private val series: TransactionSeriesRepository,
) {
    suspend operator fun invoke(categoryId: String) = CategoryUsage(
        transactions = transactions.countByCategory(categoryId),
        series = series.observeAll().first().count { it.categoryId == categoryId },
    )
}
