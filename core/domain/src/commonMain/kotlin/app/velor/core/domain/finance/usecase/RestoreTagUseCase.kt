package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.TagRepository

class RestoreTagUseCase(
    private val tags: TagRepository,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(tagId: String) = tags.restore(tagId, clock.now())
}
