package app.velor.core.data.memory

import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.data.auth.AuthTarget
import app.velor.core.data.auth.toTarget
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.repository.FinanceStorageUnavailableException
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class MemoryFinanceStorage(
    authRepository: AuthRepository,
    dispatchers: DispatcherProvider,
) : FinanceStorage {

    private class Session(val status: FinanceStorageState, val data: MemoryData)

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)
    private val lock = Mutex()
    private val session = MutableStateFlow(Session(FinanceStorageState.Opening, MemoryData()))
    private val mutableState = MutableStateFlow<FinanceStorageState>(FinanceStorageState.Opening)
    private val mutableGeneration = MutableStateFlow(0L)

    override val state: StateFlow<FinanceStorageState> = mutableState.asStateFlow()

    override val keepsDataOnDevice = false

    override val generation: StateFlow<Long> = mutableGeneration.asStateFlow()

    init {
        scope.launch {
            authRepository.authState.map { it.toTarget() }.distinctUntilChanged().collect { follow(it) }
        }
    }

    override suspend fun retry() = Unit

    override suspend fun recoverUnreadable(): Boolean = false

    suspend fun erase(userId: String) = lock.withLock {
        if (session.value.data.userId == userId) publish(FinanceStorageState.NoUser, MemoryData())
    }

    fun <R : Any> observe(select: (MemoryData) -> R): Flow<R> = session
        .map { if (it.status == FinanceStorageState.Ready) select(it.data) else null }
        .distinctUntilChanged()
        .filterNotNull()

    suspend fun <R> read(block: (MemoryData) -> R): R {
        val current = session.first { it.status != FinanceStorageState.Opening }
        return block(current.ready())
    }

    suspend fun <R> update(change: (MemoryData) -> Pair<MemoryData, R>): R {
        session.first { it.status != FinanceStorageState.Opening }
        return lock.withLock {
            val current = session.value
            val data = current.ready()
            val (next, result) = change(data)
            if (next != data) session.value = Session(current.status, next)
            result
        }
    }

    suspend fun write(change: (MemoryData) -> MemoryData) = update { change(it) to Unit }

    private fun Session.ready(): MemoryData =
        if (status == FinanceStorageState.Ready) data else throw FinanceStorageUnavailableException(status)

    private suspend fun follow(target: AuthTarget) = lock.withLock {
        val current = session.value
        when (target) {
            AuthTarget.Loading -> publish(FinanceStorageState.Opening, current.data)
            AuthTarget.SignedOut -> publish(FinanceStorageState.NoUser, MemoryData())
            is AuthTarget.User -> if (current.data.userId == target.userId) {
                publish(FinanceStorageState.Ready, current.data)
            } else {
                if (current.status != FinanceStorageState.Opening) publish(FinanceStorageState.Opening, MemoryData())
                publish(FinanceStorageState.Ready, MemoryData(target.userId))
            }
        }
    }

    private fun publish(status: FinanceStorageState, data: MemoryData) {
        session.value = Session(status, data)
        mutableState.value = status
        mutableGeneration.update { it + 1 }
    }
}
