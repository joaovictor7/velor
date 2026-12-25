package app.velor.core.data.repository

import app.velor.core.data.memory.MemoryFinanceStorage
import app.velor.core.domain.finance.repository.PrincipalCurrencyRepository
import app.velor.core.domain.finance.usecase.RecordLastAccessUseCase
import app.velor.core.domain.repository.LastAccessSnapshotRepository
import app.velor.core.domain.repository.UserDataEraser
import kotlin.coroutines.cancellation.CancellationException

internal class WebUserDataEraser(
    private val storage: MemoryFinanceStorage,
    private val recordLastAccess: RecordLastAccessUseCase,
    private val snapshots: LastAccessSnapshotRepository,
    private val principalCurrency: PrincipalCurrencyRepository,
) : UserDataEraser {
    override suspend fun erase(userId: String) {
        recordLastAccess.halt(userId)
        var failure: Throwable? = null
        val steps = listOf<suspend () -> Unit>(
            { storage.erase(userId) },
            { snapshots.clearOf(userId) },
            { principalCurrency.clearOf(userId) },
        )
        steps.forEach { step ->
            try {
                step()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                failure = failure ?: error
            }
        }
        failure?.let { throw it }
    }
}
