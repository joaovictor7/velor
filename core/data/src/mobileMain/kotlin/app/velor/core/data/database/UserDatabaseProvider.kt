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
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal sealed interface UserDatabaseOpen<out D> {
    class Opened<D>(val database: D) : UserDatabaseOpen<D>

    class Unreadable(val cause: Throwable) : UserDatabaseOpen<Nothing>

    class Failed(val cause: Throwable) : UserDatabaseOpen<Nothing>
}

internal interface UserDatabaseGateway<D : Any> {
    suspend fun open(userId: String): UserDatabaseOpen<D>

    suspend fun preserveUnreadable(userId: String)

    fun close(database: D)
}

internal sealed interface UserDatabaseState<out D> {
    data object NoUser : UserDatabaseState<Nothing>

    data object Opening : UserDatabaseState<Nothing>

    class Ready<D>(val userId: String, val database: D) : UserDatabaseState<D>

    class Unreadable(val userId: String, val cause: Throwable) : UserDatabaseState<Nothing>

    class Failed(val userId: String, val cause: Throwable) : UserDatabaseState<Nothing>
}

/**
 * Keeps the database of the signed-in user open: opens it on sign-in, swaps it when the user changes and closes it on
 * sign-out, never deleting a file. Every open, close and recovery runs under one lock, so they never overlap.
 */
internal class UserDatabaseProvider<D : Any>(
    dispatchers: DispatcherProvider,
    private val authRepository: AuthRepository,
    private val gateway: UserDatabaseGateway<D>,
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val lock = Mutex()
    private val mutableState = MutableStateFlow<UserDatabaseState<D>>(UserDatabaseState.Opening)
    private val mutableStorageState = MutableStateFlow<FinanceStorageState>(FinanceStorageState.Opening)

    val state: StateFlow<UserDatabaseState<D>> = mutableState.asStateFlow()
    val storageState: StateFlow<FinanceStorageState> = mutableStorageState.asStateFlow()

    init {
        scope.launch { authRepository.authState.collectLatest { handle(it) } }
    }

    suspend fun retry() = lock.withLock {
        val failed = mutableState.value as? UserDatabaseState.Failed ?: return@withLock
        openFor(failed.userId)
    }

    suspend fun recoverUnreadable(): Boolean = lock.withLock {
        val unreadable = mutableState.value as? UserDatabaseState.Unreadable ?: return@withLock false
        try {
            gateway.preserveUnreadable(unreadable.userId)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            return@withLock false
        }
        openFor(unreadable.userId)
        true
    }

    fun close() {
        scope.cancel()
        (mutableState.value as? UserDatabaseState.Ready)?.let { gateway.close(it.database) }
        publish(UserDatabaseState.NoUser)
    }

    private suspend fun handle(auth: AuthState) = lock.withLock {
        when (auth) {
            AuthState.Loading -> release(UserDatabaseState.Opening)
            AuthState.SignedOut -> release(UserDatabaseState.NoUser)
            is AuthState.SignedIn -> {
                val userId = auth.user.userId
                if (mutableState.value.settledUserIdOrNull() != userId) {
                    release(UserDatabaseState.Opening)
                    openFor(userId)
                }
            }
        }
    }

    private suspend fun release(next: UserDatabaseState<D>) = withContext(NonCancellable) {
        val current = mutableState.value
        publish(next)
        if (current is UserDatabaseState.Ready) gateway.close(current.database)
    }

    private suspend fun openFor(userId: String) {
        publish(UserDatabaseState.Opening)
        val result = try {
            gateway.open(userId)
        } catch (error: CancellationException) {
            withContext(NonCancellable) { publish(UserDatabaseState.Failed(userId, error)) }
            throw error
        } catch (error: Throwable) {
            UserDatabaseOpen.Failed(error)
        }
        withContext(NonCancellable) {
            publish(
                when (result) {
                    is UserDatabaseOpen.Opened -> UserDatabaseState.Ready(userId, result.database)
                    is UserDatabaseOpen.Unreadable -> UserDatabaseState.Unreadable(userId, result.cause)
                    is UserDatabaseOpen.Failed -> UserDatabaseState.Failed(userId, result.cause)
                },
            )
        }
    }

    private fun publish(next: UserDatabaseState<D>) {
        mutableState.value = next
        mutableStorageState.value = next.toStorageState()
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

internal suspend fun <D : Any, R> UserDatabaseProvider<D>.use(block: suspend (D) -> R): R {
    val settled = state.first { it !is UserDatabaseState.Opening }
    if (settled !is UserDatabaseState.Ready) throw FinanceStorageUnavailableException(storageState.value)
    return block(settled.database)
}
