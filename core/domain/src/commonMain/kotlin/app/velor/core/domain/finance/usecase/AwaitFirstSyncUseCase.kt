package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.repository.SyncLocalStore
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

/**
 * Suspends while the signed-in user still waits for the first synchronization of the database of [invoke]'s
 * generation, so the screens do not show the totals of a half received history. Returns as soon as one of these holds:
 * a run succeeded or failed before (stored state), the e-mail is not verified, there is no internet, or a run finished
 * for that generation however it ended. A failure reading any of them also returns.
 */
class AwaitFirstSyncUseCase(
    private val auth: AuthRepository,
    private val store: SyncLocalStore,
    private val finishedGeneration: StateFlow<Long?>,
    private val connectivity: Flow<Boolean>,
) {
    suspend operator fun invoke(generation: Long) {
        merge(
            store.observeState().map { it.lastSuccessAt != null || it.lastErrorCode != null },
            auth.authState.map { (it as? AuthState.SignedIn)?.user?.requiresEmailVerification == true },
            connectivity.map { online -> !online },
            finishedGeneration.map { it == generation },
        )
            .catch { emit(true) }
            .first { released -> released }
    }
}
