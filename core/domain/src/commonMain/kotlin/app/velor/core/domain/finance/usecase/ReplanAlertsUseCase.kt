package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.provider.AlertScheduler
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.AlertPreferencesRepository
import app.velor.core.domain.finance.repository.AlertRepository
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.rule.alertGroups
import app.velor.core.domain.finance.rule.pendingAlertGroups
import app.velor.core.domain.finance.rule.plannedAlerts
import app.velor.core.domain.repository.AppPreferencesRepository
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class ReplanAlertsUseCase(
    private val observeLedger: ObserveLedgerUseCase,
    private val alerts: AlertRepository,
    private val preferences: AlertPreferencesRepository,
    private val appPreferences: AppPreferencesRepository,
    private val categories: CategoryRepository,
    private val scheduler: AlertScheduler,
    private val clock: FinanceClock,
    private val dispatcher: CoroutineDispatcher,
) {
    private val lock = Mutex()

    suspend operator fun invoke() {
        if (!scheduler.isSupported) return
        withContext(dispatcher) { lock.withLock { replan() } }
    }

    private suspend fun replan() {
        val ledger = observeLedger.current()
        val now = clock.now()
        val settings = preferences.preferences.first()
        val planned = ledger.plannedAlerts(settings, clock.timeZone())
        val upcoming = alerts.replaceUpcoming(planned, now, discardBefore = now - RETENTION)
        val recent = alerts.observeAll().first().filter {
            it.notifyAt <= now && (it.day == ledger.today || it.notifyAt >= now - LATE_DELIVERY) &&
                settings.isEnabled(it.type)
        }
        val names = categories.observeAll().first()
        val hideValues = appPreferences.hideValues.first()
        scheduler.schedule(
            upcoming = ledger.alertGroups(upcoming, names, hideValues),
            due = ledger.pendingAlertGroups(recent, names, hideValues),
        )
    }

    private companion object {
        val RETENTION = 90.days
        val LATE_DELIVERY = 2.hours
    }
}
