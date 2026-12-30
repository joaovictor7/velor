package app.velor.core.data.repository

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import app.cash.turbine.test
import app.velor.core.data.datasource.PreferenceDataSource
import app.velor.core.domain.finance.model.AlertPreferences
import app.velor.core.domain.finance.model.AlertType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest

class AlertPreferencesRepositoryImplTest {

    private class InMemoryPreferenceDataSource : PreferenceDataSource {
        private val state = MutableStateFlow(preferencesOf())

        override suspend fun <T> setData(key: Preferences.Key<T>, value: T) {
            state.update { current -> current.toMutablePreferences().also { it[key] = value } }
        }

        override suspend fun <T> update(block: (MutablePreferences) -> T): T {
            val edited = state.value.toMutablePreferences()
            val result = block(edited)
            state.value = edited
            return result
        }

        override fun <T> getData(onGetValue: (Preferences) -> T) = state.map(onGetValue)
    }

    private val source = InMemoryPreferenceDataSource()
    private val repository = AlertPreferencesRepositoryImpl(source)

    @Test
    fun `GIVEN nothing stored WHEN observing THEN warns everything at nine without explanation shown`() = runTest {
        assertEquals(AlertPreferences(hour = 9, disabledTypes = emptySet()), repository.preferences.first())
        assertFalse(repository.explanationShown.first())
    }

    @Test
    fun `GIVEN a type turned off and on WHEN observing THEN follows each change`() = runTest {
        repository.preferences.test {
            awaitItem()
            repository.setEnabled(AlertType.EXPECTED_INCOME, false)
            assertEquals(setOf(AlertType.EXPECTED_INCOME), awaitItem().disabledTypes)
            repository.setEnabled(AlertType.EXPECTED_INCOME, true)
            assertEquals(emptySet(), awaitItem().disabledTypes)
        }
    }

    @Test
    fun `GIVEN an hour out of range WHEN setting or reading THEN keeps it inside the day`() = runTest {
        repository.setHour(30)
        assertEquals(23, repository.preferences.first().hour)
        repository.setHour(-2)
        assertEquals(0, repository.preferences.first().hour)
        source.setData(intPreferencesKey("alert_hour"), 99)
        assertEquals(23, repository.preferences.first().hour)
    }

    @Test
    fun `GIVEN the explanation WHEN marked THEN stays shown`() = runTest {
        repository.markExplanationShown()

        assertTrue(repository.explanationShown.first())
    }
}
