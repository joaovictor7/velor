package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.repository.SyncLocalStore
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

class AwaitFirstSyncUseCase(
    private val auth: AuthRepository,
    private val store: SyncLocalStore,
    private val finishedGeneration: StateFlow<Long?>,
    private val connectivity: Flow<Boolean>,
) {
    suspend operator fun invoke(generation: Long) {
        merge(
            store.observeState()
                .map { it.lastSuccessAt to it.lastErrorCode }
                .distinctUntilChanged()
                .map { (success, error) -> (success != null || error != null) && store.hasRecords() },
            auth.authState.map { (it as? AuthState.SignedIn)?.user?.requiresEmailVerification == true },
            connectivity.map { online -> !online },
            finishedGeneration.map { it == generation },
        )
            .catch { emit(true) }
            .first { released -> released }
    }
}
