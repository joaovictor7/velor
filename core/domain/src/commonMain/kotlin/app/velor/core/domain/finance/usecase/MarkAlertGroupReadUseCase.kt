package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.AlertType
import app.velor.core.domain.finance.repository.AlertRepository
import kotlinx.datetime.LocalDate

class MarkAlertGroupReadUseCase(private val alerts: AlertRepository) {
    suspend operator fun invoke(type: AlertType, day: LocalDate) = alerts.markGroupRead(type, day)
}
