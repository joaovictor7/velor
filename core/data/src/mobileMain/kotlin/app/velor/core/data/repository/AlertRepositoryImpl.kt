package app.velor.core.data.repository

import app.velor.core.data.database.UserDatabaseProvider
import app.velor.core.data.database.observe
import app.velor.core.data.database.use
import app.velor.core.data.mapper.toDomain
import app.velor.core.data.mapper.toEntity
import app.velor.core.database.VelorDatabase
import app.velor.core.domain.finance.model.Alert
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.domain.finance.repository.AlertRepository
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

internal class AlertRepositoryImpl(
    private val databases: UserDatabaseProvider<VelorDatabase>,
) : AlertRepository {

    override fun observeAll(): Flow<List<Alert>> =
        databases.observe { db ->
            db.alertDao().observeAll().map { list -> list.map { it.toDomain() } }
        }

    override suspend fun replaceUpcoming(planned: List<Alert>, now: Instant, discardBefore: Instant): List<Alert> =
        databases.use { db ->
            db.alertDao().replaceUpcoming(
                planned.map { it.toEntity() },
                now.toEpochMilliseconds(),
                discardBefore.toEpochMilliseconds(),
            ).map { it.toDomain() }
        }

    override suspend fun markAllRead(until: Instant) =
        databases.use { it.alertDao().markAllRead(until.toEpochMilliseconds()) }

    override suspend fun markGroupRead(type: AlertType, day: LocalDate) =
        databases.use { it.alertDao().markGroupRead(type.name, day.toString()) }
}
