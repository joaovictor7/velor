package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.repository.FinancialTransactionRepository

class GetTagUsageUseCase(private val transactions: FinancialTransactionRepository) {
    suspend operator fun invoke(tagId: String): Int = transactions.countByTag(tagId)
}
