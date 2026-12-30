package app.velor.feature.home.presentation

import app.velor.core.domain.finance.model.Alert
import app.velor.core.domain.finance.model.AlertPreferences
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.domain.finance.repository.AlertPreferencesRepository
import app.velor.core.domain.finance.repository.AlertRepository
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate

internal class FakeAlertPreferencesRepository(shown: Boolean = false) : AlertPreferencesRepository {
    override val preferences = MutableStateFlow(AlertPreferences())
    override val explanationShown = MutableStateFlow(shown)

    override suspend fun markExplanationShown() {
        explanationShown.value = true
    }

    override suspend fun setEnabled(type: AlertType, enabled: Boolean) = Unit

    override suspend fun setHour(hour: Int) = Unit
}

internal class FakeAlerts(initial: List<Alert> = emptyList()) : AlertRepository {
    val rows = MutableStateFlow(initial)
    val readUntil = mutableListOf<Instant>()
    var failReading = false
    var failMarking = false

    override fun observeAll(): Flow<List<Alert>> = if (failReading) flow { error("disk") } else rows

    override suspend fun replaceUpcoming(planned: List<Alert>, now: Instant, discardBefore: Instant) =
        emptyList<Alert>()

    override suspend fun markAllRead(until: Instant) {
        if (failMarking) error("disk")
        readUntil += until
        rows.update { stored -> stored.map { if (it.notifyAt <= until) it.copy(read = true) else it } }
    }

    override suspend fun markGroupRead(type: AlertType, day: LocalDate) = Unit
}
