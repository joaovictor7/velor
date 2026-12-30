package app.velor.core.data.alert

import app.velor.core.common.application.ApplicationRunner
import app.velor.core.domain.finance.provider.AlertScheduler
import app.velor.core.domain.finance.repository.AlertPreferencesRepository
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.ReplanAlertsUseCase
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AppPreferencesRepository
import app.velor.core.domain.repository.AuthRepository
import co.touchlab.kermit.Logger
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch

internal class AlertTriggers(
    private val auth: AuthRepository,
    private val storage: FinanceStorage,
    private val observeLedger: ObserveLedgerUseCase,
    private val categories: CategoryRepository,
    private val preferences: AlertPreferencesRepository,
    private val appPreferences: AppPreferencesRepository,
    private val scheduler: AlertScheduler,
    private val replan: ReplanAlertsUseCase,
    private val scope: CoroutineScope,
    private val settleTime: Duration = 1.seconds,
    private val retryDelay: Duration = 30.seconds,
) : ApplicationRunner {

    private sealed interface Session {
        data object Unsettled : Session

        data object SignedOut : Session

        data class Ready(val userId: String, val generation: Long) : Session
    }

    override fun onCreate() {
        scope.launch {
            combine(auth.authState, storage.state, storage.generation) { state, opened, generation ->
                session(state, opened, generation)
            }
                .distinctUntilChanged()
                .collectLatest { current ->
                    when (current) {
                        Session.Unsettled -> Unit
                        Session.SignedOut -> cancelScheduled()
                        is Session.Ready -> follow()
                    }
                }
        }
    }

    private fun session(state: AuthState, opened: FinanceStorageState, generation: Long): Session {
        if (state is AuthState.Loading) return Session.Unsettled
        val user = (state as? AuthState.SignedIn)?.user?.takeIf { !it.requiresEmailVerification }
        return when {
            user == null -> Session.SignedOut
            opened == FinanceStorageState.Ready -> Session.Ready(user.userId, generation)
            else -> Session.Unsettled
        }
    }

    private suspend fun cancelScheduled() {
        try {
            scheduler.cancelAll()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Logger.w(tag = TAG) { "Could not cancel the scheduled alerts: ${error::class.simpleName}" }
        }
    }

    @OptIn(FlowPreview::class)
    private suspend fun follow() {
        combine(
            observeLedger(),
            categories.observeAll(),
            preferences.preferences,
            appPreferences.hideValues,
        ) { _, _, _, _ -> }
            .debounce(settleTime)
            .retryWhen { _, _ ->
                delay(retryDelay)
                true
            }
            .collect {
                try {
                    replan()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Logger.w(tag = TAG) { "Could not replan the alerts: ${error::class.simpleName}" }
                }
            }
    }

    private companion object {
        const val TAG = "AlertTriggers"
    }
}
