package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.TagRepository

class DeleteTagUseCase(
    private val tags: TagRepository,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(tagId: String): Boolean {
        if (tags.get(tagId) == null) return false
        tags.delete(tagId, clock.now())
        return true
    }
}
