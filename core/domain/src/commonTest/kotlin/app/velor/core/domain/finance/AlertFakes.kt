package app.velor.core.domain.finance

import app.velor.core.domain.finance.model.Alert
import app.velor.core.domain.finance.model.AlertGroup
import app.velor.core.domain.finance.model.AlertPreferences
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.domain.finance.provider.AlertScheduler
import app.velor.core.domain.finance.repository.AlertPreferencesRepository
import app.velor.core.domain.finance.repository.AlertRepository
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.enums.Theme
import app.velor.core.domain.repository.AppPreferencesRepository
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate

internal class FakeAlertRepository(initial: List<Alert> = emptyList()) : AlertRepository {
    val rows = MutableStateFlow(initial)
    var replacements = 0
    var discardedBefore: Instant? = null
    var readUntil: Instant? = null
    var markFailure: Throwable? = null
    val markedGroups = mutableListOf<Pair<AlertType, LocalDate>>()

    override fun observeAll() = rows

    override suspend fun replaceUpcoming(planned: List<Alert>, now: Instant, discardBefore: Instant): List<Alert> {
        replacements++
        discardedBefore = discardBefore
        val upcoming = planned.filter { it.notifyAt > now }
        rows.update { stored -> stored.filter { it.notifyAt <= now } + upcoming }
        return upcoming
    }

    override suspend fun markAllRead(until: Instant) {
        readUntil = until
        rows.update { stored -> stored.map { if (it.notifyAt <= until) it.copy(read = true) else it } }
    }

    override suspend fun markGroupRead(type: AlertType, day: LocalDate) {
        markFailure?.let { throw it }
        markedGroups += type to day
    }
}

internal class FakeAlertScheduler(override var isSupported: Boolean = true) : AlertScheduler {
    val scheduled = mutableListOf<List<AlertGroup>>()
    val due = mutableListOf<List<AlertGroup>>()
    var cancellations = 0

    override suspend fun schedule(upcoming: List<AlertGroup>, due: List<AlertGroup>) {
        scheduled += upcoming
        this.due += due
    }

    override suspend fun cancelAll() {
        cancellations++
    }
}

internal class FakeAlertPreferences(initial: AlertPreferences = AlertPreferences()) : AlertPreferencesRepository {
    override val preferences = MutableStateFlow(initial)
    override val explanationShown = MutableStateFlow(false)

    override suspend fun markExplanationShown() {
        explanationShown.value = true
    }

    override suspend fun setEnabled(type: AlertType, enabled: Boolean) {
        preferences.update {
            it.copy(disabledTypes = if (enabled) it.disabledTypes - type else it.disabledTypes + type)
        }
    }

    override suspend fun setHour(hour: Int) {
        preferences.update { it.copy(hour = hour) }
    }
}

internal class FakeHideValues : AppPreferencesRepository {
    override val theme = MutableStateFlow(Theme.AUTO)
    override val hideValues = MutableStateFlow(false)

    override suspend fun setTheme(theme: Theme) {
        this.theme.value = theme
    }

    override suspend fun setHideValues(hidden: Boolean) {
        hideValues.value = hidden
    }
}

internal class FakeAlertStorage(initial: FinanceStorageState = FinanceStorageState.Ready) : FinanceStorage {
    override val state = MutableStateFlow(initial)
    override val generation = MutableStateFlow(1L)
    override val keepsDataOnDevice = true

    override suspend fun retry() = Unit

    override suspend fun recoverUnreadable() = false
}
