package app.velor.core.domain.finance.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class ObserveUnreadAlertCountUseCase(private val observeAlerts: ObserveAlertsUseCase) {
    operator fun invoke(): Flow<Int> = observeAlerts()
        .map { days -> days.sumOf { day -> day.entries.count { !it.read } } }
        .distinctUntilChanged()
}
