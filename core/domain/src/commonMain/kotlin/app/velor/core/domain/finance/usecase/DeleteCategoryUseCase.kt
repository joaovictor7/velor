package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.CategoryRepository

/**
 * Deletes the category; its transactions are shown under "Outros" of the same flow. Returns false, deleting nothing,
 * when the category does not exist or is protected.
 */
class DeleteCategoryUseCase(
    private val categories: CategoryRepository,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(categoryId: String): Boolean {
        val category = categories.get(categoryId) ?: return false
        if (category.isProtected) return false
        categories.delete(categoryId, clock.now())
        return true
    }
}
