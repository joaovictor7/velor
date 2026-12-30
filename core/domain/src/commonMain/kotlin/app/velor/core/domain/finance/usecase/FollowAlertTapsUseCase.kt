package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.AlertTap
import app.velor.core.domain.finance.model.AlertTarget
import app.velor.core.domain.finance.provider.AlertTapCenter
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.rule.alertTarget
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.StartDestination
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.transformLatest

class FollowAlertTapsUseCase(
    private val taps: AlertTapCenter,
    private val auth: AuthRepository,
    private val storage: FinanceStorage,
    private val observeLedger: ObserveLedgerUseCase,
    private val markGroupRead: MarkAlertGroupReadUseCase,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(
        canShow: suspend (AlertTarget) -> Boolean = { true },
    ): Flow<AlertTarget> = taps.pending.filterNotNull().transformLatest { tap ->
        val user = auth.authState
            .mapNotNull { (it as? AuthState.SignedIn)?.user }
            .first { it.userId != tap.userId || it.startDestination == StartDestination.HOME }
        if (user.userId == tap.userId) {
            val target = targetOf(tap)
            if (target != null && canShow(target)) {
                try {
                    markGroupRead(tap.type, tap.day)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                }
                emit(target)
            }
        }
        taps.consume(tap)
    }

    private suspend fun targetOf(tap: AlertTap): AlertTarget? = try {
        storage.state.first { it == FinanceStorageState.Ready }
        observeLedger().first().alertTarget(tap.type, tap.targetIds)
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        null
    }
}
