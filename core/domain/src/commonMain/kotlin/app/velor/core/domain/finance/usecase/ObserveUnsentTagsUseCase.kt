package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.repository.SyncLocalStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf

class ObserveUnsentTagsUseCase(
    private val store: SyncLocalStore,
    private val refusedIds: Flow<Set<String>> = flowOf(emptySet()),
) {
    operator fun invoke(): Flow<Set<String>> =
        combine(store.observePendingIds(), refusedIds) { pending, refused -> pending.tags - refused }
            .distinctUntilChanged()
}
