package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.AlertRepository

class MarkAllAlertsReadUseCase(private val alerts: AlertRepository, private val clock: FinanceClock) {
    suspend operator fun invoke() = alerts.markAllRead(until = clock.now())
}
