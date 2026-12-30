package app.velor.core.data.sync

import app.velor.core.data.background.BackgroundWorker
import app.velor.core.data.background.WorkResult
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.usecase.SyncOutcome
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AuthRepository
import co.touchlab.kermit.Logger
import kotlinx.coroutines.flow.first
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

internal class SyncBackgroundWorker(
    private val auth: AuthRepository,
    private val storage: FinanceStorage,
    private val sync: suspend () -> SyncOutcome,
    private val reporter: SyncFailureReporter,
    private val afterSync: suspend () -> Unit = {},
    private val budget: Duration = DEFAULT_BUDGET,
) : BackgroundWorker {

    override val key = SYNC_WORKER_KEY

    override suspend fun doWork(): WorkResult {
        var synced: WorkResult? = null
        return withTimeoutOrNull(budget) { guarded { synced = it } } ?: synced ?: WorkResult.Retry
    }

    private suspend fun guarded(onSynced: (WorkResult) -> Unit): WorkResult = try {
        run(onSynced)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        try {
            reporter.report(error)
        } catch (reporting: CancellationException) {
            throw reporting
        } catch (reporting: Exception) {
        }
        WorkResult.Success
    }

    private suspend fun run(onSynced: (WorkResult) -> Unit): WorkResult {
        val user = (auth.authState.first { it !is AuthState.Loading } as? AuthState.SignedIn)?.user
        if (user == null || user.requiresEmailVerification) return WorkResult.Success
        val opened = storage.state.first {
            it is FinanceStorageState.Ready || it is FinanceStorageState.Unreadable || it is FinanceStorageState.Failed
        }
        return when (opened) {
            FinanceStorageState.Ready -> sync().toWorkResult().also {
                onSynced(it)
                runAfterSync()
            }
            FinanceStorageState.Failed -> WorkResult.Retry
            else -> WorkResult.Success
        }
    }

    private suspend fun runAfterSync() {
        try {
            afterSync()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Logger.w(tag = TAG) { "Could not finish the work after the sync: ${error::class.simpleName}" }
        }
    }

    private fun SyncOutcome.toWorkResult() = when (this) {
        is SyncOutcome.Completed,
        SyncOutcome.EmailNotVerified,
        SyncOutcome.UpdateRequired,
        SyncOutcome.SessionInvalid,
        SyncOutcome.OwnerChanged,
        is SyncOutcome.RateLimited -> WorkResult.Success
        SyncOutcome.Offline,
        SyncOutcome.ServerError,
        SyncOutcome.StorageUnavailable,
        SyncOutcome.Interrupted -> WorkResult.Retry
    }

    companion object {
        private const val TAG = "SyncBackgroundWorker"
        val DEFAULT_BUDGET = 20.seconds
    }
}
