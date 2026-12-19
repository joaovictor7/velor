package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryDraft
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.rule.hasSiglaConflict
import kotlinx.coroutines.flow.first

/**
 * Creates the category, or updates the stored one when the draft has an id. Returns the validation error without
 * writing anything when the category is invalid, [FinanceError.DuplicateSigla] when another category already uses the
 * sigla, [FinanceError.FlowLocked] when the flow changes on a protected category or one that transactions or series
 * use, and [FinanceError.CategoryNotFound] when editing one that is gone.
 */
class SaveCategoryUseCase(
    private val categories: CategoryRepository,
    private val usage: GetCategoryUsageUseCase,
    private val clock: FinanceClock,
    private val ids: IdGenerator,
) {
    suspend operator fun invoke(draft: CategoryDraft): FinanceResult<Category> {
        val now = clock.now()
        val stored = draft.id?.let { categories.get(it) }
        if (stored == null && !draft.creating) return FinanceError.CategoryNotFound.failure()
        val base = Category(
            id = stored?.id ?: draft.id ?: ids.newId(),
            name = draft.name,
            sigla = draft.sigla,
            flow = draft.flow,
            systemKey = stored?.systemKey,
            createdAt = stored?.createdAt ?: now,
            updatedAt = now,
        )
        val validated = base.validated()
        val category = (validated as? FinanceResult.Success)?.value ?: return validated
        if (hasSiglaConflict(category.sigla, categories.observeAll().first(), ignoreId = category.id)) {
            return FinanceError.DuplicateSigla.failure()
        }
        if (stored != null && stored.flow != category.flow && (stored.isProtected || usage(stored.id).inUse)) {
            return FinanceError.FlowLocked.failure()
        }
        categories.upsert(category)
        return validated
    }
}
