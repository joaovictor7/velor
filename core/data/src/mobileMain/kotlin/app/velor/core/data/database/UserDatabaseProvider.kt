package app.velor.core.data.database

import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.repository.FinanceStorageUnavailableException
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal sealed interface UserDatabaseOpen<out D> {
    class Opened<D>(val database: D) : UserDatabaseOpen<D>

    class Unreadable(val cause: Throwable) : UserDatabaseOpen<Nothing>

    class Failed(val cause: Throwable) : UserDatabaseOpen<Nothing>
}

internal interface UserDatabaseGateway<D : Any> {
    suspend fun open(userId: String): UserDatabaseOpen<D>

    suspend fun preserveUnreadable(userId: String)

    suspend fun delete(userId: String)

    fun close(database: D)
}

internal enum class UserDatabaseFailure { UNREADABLE, FAILED }

internal fun interface UserDatabaseFailureReporter {
    suspend fun report(failure: UserDatabaseFailure, cause: Throwable)
}

internal sealed interface UserDatabaseState<out D> {
    data object NoUser : UserDatabaseState<Nothing>

    data object Opening : UserDatabaseState<Nothing>

    class Ready<D>(val userId: String, val database: D) : UserDatabaseState<D> {
        private val users = MutableStateFlow(0)

        fun tryAcquire(): Boolean {
            while (true) {
                val current = users.value
                if (current < 0) return false
                if (users.compareAndSet(current, current + 1)) return true
            }
        }

        fun leave() = users.update { it - 1 }

        fun closeGate() = users.update { it or Int.MIN_VALUE }

        suspend fun awaitIdle() = users.first { (it and Int.MAX_VALUE) == 0 }
    }

    class Unreadable(val userId: String) : UserDatabaseState<Nothing>

    class Failed(val userId: String) : UserDatabaseState<Nothing>
}

private sealed interface Target {
    data object Loading : Target

    data object SignedOut : Target

    data class User(val userId: String) : Target
}

private fun AuthState.toTarget(): Target = when (this) {
    AuthState.Loading -> Target.Loading
    AuthState.SignedOut -> Target.SignedOut
    is AuthState.SignedIn -> Target.User(user.userId)
}

/**
 * Keeps the database of the signed-in user open: opens it on sign-in, swaps it when the user changes and closes it on
 * sign-out, never deleting a file. Every open, close and recovery runs under one lock, so they never overlap, and a
 * database is closed only after the calls in progress end (or after a limit, so leaving never hangs).
 */
internal class UserDatabaseProvider<D : Any>(
    dispatchers: DispatcherProvider,
    private val authRepository: AuthRepository,
    private val gateway: UserDatabaseGateway<D>,
    private val reporter: UserDatabaseFailureReporter,
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val lock = Mutex()
    private val mutableState = MutableStateFlow<UserDatabaseState<D>>(UserDatabaseState.Opening)
    private val mutableStorageState = MutableStateFlow<FinanceStorageState>(FinanceStorageState.Opening)
    private val mutableGeneration = MutableStateFlow(0L)

    val state: StateFlow<UserDatabaseState<D>> = mutableState.asStateFlow()
    val storageState: StateFlow<FinanceStorageState> = mutableStorageState.asStateFlow()
    val generation: StateFlow<Long> = mutableGeneration.asStateFlow()

    init {
        scope.launch {
            authRepository.authState.map { it.toTarget() }.distinctUntilChanged().collectLatest { handle(it) }
        }
    }

    suspend fun retry() = lock.withLock {
        val failed = mutableState.value as? UserDatabaseState.Failed ?: return@withLock
        openFor(failed.userId)
    }

    suspend fun recoverUnreadable(): Boolean = lock.withLock {
        val unreadable = mutableState.value as? UserDatabaseState.Unreadable ?: return@withLock false
        val moved = withContext(NonCancellable) {
            try {
                gateway.preserveUnreadable(unreadable.userId)
                true
            } catch (_: Throwable) {
                false
            }
        }
        if (moved) openFor(unreadable.userId)
        moved
    }

    suspend fun deleteUser(userId: String) = lock.withLock {
        val owner = when (val current = mutableState.value) {
            is UserDatabaseState.Ready -> current.userId
            is UserDatabaseState.Unreadable -> current.userId
            is UserDatabaseState.Failed -> current.userId
            else -> null
        }
        if (owner == userId) release(UserDatabaseState.NoUser)
        withContext(NonCancellable) { gateway.delete(userId) }
    }

    suspend fun close() {
        scope.cancel()
        lock.withLock { release(UserDatabaseState.NoUser) }
    }

    private suspend fun handle(target: Target) = lock.withLock {
        when (target) {
            Target.Loading -> release(UserDatabaseState.Opening)
            Target.SignedOut -> release(UserDatabaseState.NoUser)
            is Target.User -> if (mutableState.value.settledUserIdOrNull() != target.userId) {
                release(UserDatabaseState.Opening)
                openFor(target.userId)
            }
        }
    }

    private suspend fun release(next: UserDatabaseState<D>) = withContext(NonCancellable) {
        val current = mutableState.value
        publish(next)
        if (current is UserDatabaseState.Ready) {
            current.closeGate()
            withTimeoutOrNull(CLOSE_WAIT_MS) { current.awaitIdle() }
            try {
                gateway.close(current.database)
            } catch (_: Throwable) {
                return@withContext
            }
        }
    }

    private suspend fun openFor(userId: String) {
        publish(UserDatabaseState.Opening)
        val result = withContext(NonCancellable) {
            try {
                gateway.open(userId)
            } catch (error: Throwable) {
                UserDatabaseOpen.Failed(error)
            }
        }
        when (result) {
            is UserDatabaseOpen.Opened -> publish(UserDatabaseState.Ready(userId, result.database))
            is UserDatabaseOpen.Unreadable -> {
                publish(UserDatabaseState.Unreadable(userId))
                report(UserDatabaseFailure.UNREADABLE, result.cause)
            }
            is UserDatabaseOpen.Failed -> {
                publish(UserDatabaseState.Failed(userId))
                report(UserDatabaseFailure.FAILED, result.cause)
            }
        }
    }

    private fun report(failure: UserDatabaseFailure, cause: Throwable) {
        scope.launch {
            try {
                reporter.report(failure, cause)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Throwable) {
                return@launch
            }
        }
    }

    private fun publish(next: UserDatabaseState<D>) {
        mutableState.value = next
        mutableStorageState.value = next.toStorageState()
        mutableGeneration.update { it + 1 }
    }

    private companion object {
        const val CLOSE_WAIT_MS = 3_000L
    }
}

private fun UserDatabaseState<*>.settledUserIdOrNull(): String? = when (this) {
    is UserDatabaseState.Ready -> userId
    is UserDatabaseState.Unreadable -> userId
    else -> null
}

private fun UserDatabaseState<*>.toStorageState(): FinanceStorageState = when (this) {
    UserDatabaseState.NoUser -> FinanceStorageState.NoUser
    UserDatabaseState.Opening -> FinanceStorageState.Opening
    is UserDatabaseState.Ready -> FinanceStorageState.Ready
    is UserDatabaseState.Unreadable -> FinanceStorageState.Unreadable
    is UserDatabaseState.Failed -> FinanceStorageState.Failed
}

/**
 * Follows the current user: each time the database changes the previous flow is dropped, so nothing from the previous
 * user is delivered. Emits nothing while there is no ready database.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun <D : Any, R> UserDatabaseProvider<D>.observe(block: (D) -> Flow<R>): Flow<R> =
    state.flatMapLatest { current ->
        if (current is UserDatabaseState.Ready) {
            block(current.database).catch { if (state.value === current) throw it }
        } else {
            emptyFlow()
        }
    }

/**
 * Runs [block] on the ready database; the database stays open until it ends. Fails with
 * [FinanceStorageUnavailableException] when there is no ready database or the user changed while it ran.
 */
internal suspend fun <D : Any, R> UserDatabaseProvider<D>.use(block: suspend (D) -> R): R =
    useOwned { _, database -> block(database) }

internal suspend fun <D : Any, R> UserDatabaseProvider<D>.useOwned(block: suspend (userId: String, D) -> R): R {
    while (true) {
        val settled = state.first { it !is UserDatabaseState.Opening }
        if (settled !is UserDatabaseState.Ready) throw FinanceStorageUnavailableException(storageState.value)
        if (!settled.tryAcquire()) {
            state.first { it !== settled }
            continue
        }
        try {
            return block(settled.userId, settled.database)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            if (state.value !== settled) throw FinanceStorageUnavailableException(storageState.value)
            throw error
        } finally {
            settled.leave()
        }
    }
}
