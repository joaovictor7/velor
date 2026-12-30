package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.Alert
import app.velor.core.domain.finance.model.AlertDay
import app.velor.core.domain.finance.model.AlertEntry
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.AlertPreferencesRepository
import app.velor.core.domain.finance.repository.AlertRepository
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.rule.alertItems
import app.velor.core.domain.repository.AppPreferencesRepository
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

class ObserveAlertsUseCase(
    private val observeLedger: ObserveLedgerUseCase,
    private val alerts: AlertRepository,
    private val preferences: AlertPreferencesRepository,
    private val appPreferences: AppPreferencesRepository,
    private val categories: CategoryRepository,
    private val clock: FinanceClock,
    private val dispatcher: CoroutineDispatcher,
) {
    operator fun invoke(): Flow<List<AlertDay>> {
        val delivered = combine(alerts.observeAll(), preferences.preferences, minutes()) { stored, settings, _ ->
            val now = clock.now()
            stored.filter { it.notifyAt <= now && settings.isEnabled(it.type) }
        }.distinctUntilChanged()
        return combine(
            delivered,
            observeLedger(),
            categories.observeAll(),
            appPreferences.hideValues,
        ) { visible, ledger, names, hideValues ->
            val newestFirst = visible.sortedWith(compareByDescending<Alert> { it.notifyAt }.thenBy { it.id })
            val alertsById = newestFirst.associateBy { it.id }
            ledger.alertItems(newestFirst, names, hideValues)
                .groupBy { alertsById.getValue(it.alertId).day }
                .map { (day, items) ->
                    AlertDay(day, items.map { AlertEntry(it, alertsById.getValue(it.alertId).read) })
                }
                .sortedByDescending { it.day }
        }.distinctUntilChanged().flowOn(dispatcher)
    }

    private fun minutes(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(1.minutes)
        }
    }
}
