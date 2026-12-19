package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.rule.defaultCategories

/** Safe to call on every opening: categories that exist, deleted ones included, are left as they are. */
class SeedDefaultCategoriesUseCase(
    private val categories: CategoryRepository,
    private val ids: IdGenerator,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(nameOf: (DefaultCategory) -> String) {
        categories.insertMissing(defaultCategories(ids, clock.now(), nameOf))
    }
}
