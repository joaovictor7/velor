package app.velor.core.domain.finance.repository

import app.velor.core.domain.finance.model.Alert
import app.velor.core.domain.finance.model.AlertType
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

interface AlertRepository {

    fun observeAll(): Flow<List<Alert>>

    suspend fun replaceUpcoming(planned: List<Alert>, now: Instant, discardBefore: Instant): List<Alert>

    suspend fun markAllRead(until: Instant)

    suspend fun markGroupRead(type: AlertType, day: LocalDate)
}
