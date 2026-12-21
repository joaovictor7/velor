package app.velor.core.data.repository

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.preferencesOf
import app.cash.turbine.test
import app.velor.core.data.datasource.PreferenceDataSource
import app.velor.core.domain.enums.Theme
import app.velor.core.testing.BaseTest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppPreferencesRepositoryImplTest : BaseTest() {

    private class InMemoryPreferenceDataSource : PreferenceDataSource {
        private val state = MutableStateFlow<Preferences>(preferencesOf())

        override suspend fun <T> setData(key: Preferences.Key<T>, value: T) {
            state.update { current -> current.toMutablePreferences().also { it[key] = value } }
        }

        override suspend fun <T> update(block: (MutablePreferences) -> T): T {
            val edited = state.value.toMutablePreferences()
            val result = block(edited)
            state.value = edited
            return result
        }

        override suspend fun <T> removeData(key: Preferences.Key<T>) {
            state.update { current -> current.toMutablePreferences().also { it.remove(key) } }
        }

        override fun <T> getData(onGetValue: (Preferences) -> T) = state.map(onGetValue)
    }

    private val repository = AppPreferencesRepositoryImpl(InMemoryPreferenceDataSource())

    @Test
    fun `GIVEN nothing stored WHEN observing THEN follows the system theme and shows values`() = runTest {
        repository.theme.test { assertEquals(Theme.AUTO, awaitItem()) }
        repository.hideValues.test { assertFalse(awaitItem()) }
    }

    @Test
    fun `GIVEN a stored theme WHEN observing THEN emits it and later changes`() = runTest {
        repository.theme.test {
            assertEquals(Theme.AUTO, awaitItem())
            repository.setTheme(Theme.DARK)
            assertEquals(Theme.DARK, awaitItem())
            repository.setTheme(Theme.LIGHT)
            assertEquals(Theme.LIGHT, awaitItem())
        }
    }

    @Test
    fun `GIVEN values shown WHEN hiding THEN emits true and survives a new observer`() = runTest {
        repository.setHideValues(true)

        repository.hideValues.test { assertTrue(awaitItem()) }
    }
}
