package app.velor.core.domain.finance.repository

import kotlinx.coroutines.flow.StateFlow

sealed interface FinanceStorageState {
    /** No user is signed in. */
    data object NoUser : FinanceStorageState

    /** The database of the signed-in user is being opened or switched. */
    data object Opening : FinanceStorageState

    data object Ready : FinanceStorageState

    /** The file exists but cannot be read (corrupted or key lost); [FinanceStorage.recoverUnreadable] leaves it. */
    data object Unreadable : FinanceStorageState

    /** Could not open for a reason that may pass (such as the keystore); [FinanceStorage.retry] tries again. */
    data object Failed : FinanceStorageState
}

/** Thrown by repository calls made while the storage is not [FinanceStorageState.Ready]. */
class FinanceStorageUnavailableException(val state: FinanceStorageState) :
    IllegalStateException("Finance storage is not ready: $state")

/**
 * The local database of the signed-in user. Repository reads in `Flow` emit nothing while the state is not
 * [FinanceStorageState.Ready] and follow the current user; suspend calls throw [FinanceStorageUnavailableException].
 */
interface FinanceStorage {
    val state: StateFlow<FinanceStorageState>

    /** Tries to open again after [FinanceStorageState.Failed]; does nothing in other states. */
    suspend fun retry()

    /**
     * Moves the unreadable file aside under a preserved name (never deletes it) and starts an empty database.
     * Returns false when the state is not [FinanceStorageState.Unreadable] or the file could not be moved.
     */
    suspend fun recoverUnreadable(): Boolean
}
