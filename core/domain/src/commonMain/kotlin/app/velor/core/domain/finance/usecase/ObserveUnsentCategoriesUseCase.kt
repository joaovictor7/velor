package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.repository.SyncLocalStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf

/**
 * The ids of the categories with a local change waiting to be sent, unless the id is in [refusedIds] (the server
 * refused it, so a new run will not send it). Emits only while the storage is ready.
 */
class ObserveUnsentCategoriesUseCase(
    private val store: SyncLocalStore,
    private val refusedIds: Flow<Set<String>> = flowOf(emptySet()),
) {
    operator fun invoke(): Flow<Set<String>> =
        combine(store.observePendingIds(), refusedIds) { pending, refused -> pending.categories - refused }
            .distinctUntilChanged()
}
