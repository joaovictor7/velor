package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.repository.TagRepository
import app.velor.core.domain.finance.rule.foldForSearch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ObserveTagsUseCase(private val tags: TagRepository) {
    operator fun invoke(): Flow<List<Tag>> = tags.observeAll().map { list ->
        list.sortedWith(compareBy<Tag> { it.name.foldForSearch() }.thenBy { it.createdAt }.thenBy { it.id })
    }
}
