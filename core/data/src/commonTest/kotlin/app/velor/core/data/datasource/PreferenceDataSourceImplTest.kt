package app.velor.core.data.datasource

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import app.cash.turbine.test
import app.velor.core.testing.BaseTest
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.mock
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PreferenceDataSourceImplTest : BaseTest() {

    private val key = intPreferencesKey("some_key")
    private val dataStore = mock<DataStore<Preferences>>()
    private val dataSource = PreferenceDataSourceImpl(dataStore)

    @Test
    fun `GIVEN stored preferences WHEN get data THEN maps the stored value`() = runTest {
        every { dataStore.data } returns flowOf(preferencesOf(key to 7))

        dataSource.getData { it[key] ?: 0 }.test {
            assertEquals(7, awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `GIVEN empty preferences WHEN get data THEN maps the fallback value`() = runTest {
        every { dataStore.data } returns flowOf(preferencesOf())

        dataSource.getData { it[key] ?: -1 }.test {
            assertEquals(-1, awaitItem())
            awaitComplete()
        }
    }
}
