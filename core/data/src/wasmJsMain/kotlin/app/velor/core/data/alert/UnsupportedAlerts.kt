package app.velor.core.data.alert

import app.velor.core.domain.finance.model.Alert
import app.velor.core.domain.finance.model.AlertGroup
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.domain.finance.provider.AlertScheduler
import app.velor.core.domain.finance.repository.AlertRepository
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.LocalDate

internal class UnsupportedAlertScheduler : AlertScheduler {
    override val isSupported = false

    override suspend fun schedule(upcoming: List<AlertGroup>, due: List<AlertGroup>) = Unit

    override suspend fun cancelAll() = Unit
}

internal class UnsupportedAlertRepository : AlertRepository {
    override fun observeAll(): Flow<List<Alert>> = flowOf(emptyList())

    override suspend fun replaceUpcoming(planned: List<Alert>, now: Instant, discardBefore: Instant) =
        emptyList<Alert>()

    override suspend fun markAllRead(until: Instant) = Unit

    override suspend fun markGroupRead(type: AlertType, day: LocalDate) = Unit
}
