package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.repository.TagRepository
import kotlinx.coroutines.flow.first

internal suspend fun TagRepository.hiddenAmong(ids: Collection<String>): Set<String> =
    if (ids.isEmpty()) emptySet() else ids.toSet() - observeAll().first().mapTo(HashSet()) { it.id }
