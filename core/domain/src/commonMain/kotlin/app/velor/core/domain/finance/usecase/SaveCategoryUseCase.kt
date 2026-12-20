package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryDraft
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.rule.suggestedSigla
import kotlinx.coroutines.flow.first

private const val SIGLA_PADDING = '-'

/**
 * Creates the category, or updates the stored one when the draft has an id. The sigla is filled in from the name when
 * the category is created and never blocks the save. A draft without an icon keeps the stored one. Returns the
 * validation error without writing anything when the category is invalid, [FinanceError.FlowLocked] when the flow
 * changes on a protected category or one that transactions or series use, and [FinanceError.CategoryNotFound] when
 * editing one that is gone.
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
            sigla = stored?.sigla ?: autoSigla(draft.name),
            flow = draft.flow,
            systemKey = stored?.systemKey,
            createdAt = stored?.createdAt ?: now,
            updatedAt = now,
            icon = draft.icon ?: stored?.icon,
        )
        val validated = base.validated()
        val category = (validated as? FinanceResult.Success)?.value ?: return validated
        if (stored != null && stored.flow != category.flow && (stored.isProtected || usage(stored.id).inUse)) {
            return FinanceError.FlowLocked.failure()
        }
        categories.upsert(category)
        return validated
    }

    private suspend fun autoSigla(name: String): String {
        val taken = categories.observeAll().first().map { it.sigla }
        return suggestedSigla(name.trim(), taken).take(FinanceLimits.SIGLA_LENGTH)
            .padEnd(FinanceLimits.SIGLA_LENGTH, SIGLA_PADDING)
    }
}
