package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.model.TagDraft
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.model.flatMap
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.TagRepository
import app.velor.core.domain.finance.rule.foldForSearch
import kotlinx.coroutines.flow.first

class SaveTagUseCase(
    private val tags: TagRepository,
    private val clock: FinanceClock,
    private val ids: IdGenerator,
) {
    suspend operator fun invoke(draft: TagDraft): FinanceResult<Tag> {
        val now = clock.now()
        val stored = draft.id?.let { tags.get(it) }
        if (stored == null && !draft.creating) return FinanceError.TagNotFound.failure()
        val base = Tag(
            id = stored?.id ?: draft.id ?: ids.newId(),
            name = draft.name,
            createdAt = stored?.createdAt ?: now,
            updatedAt = now,
        )
        return base.validated().flatMap { tag ->
            val name = tag.name.foldForSearch()
            val taken = tags.observeAll().first().any { it.id != tag.id && it.name.foldForSearch() == name }
            if (taken) return@flatMap FinanceError.DuplicateTagName.failure()
            tags.upsert(tag)
            FinanceResult.Success(tag)
        }
    }
}
