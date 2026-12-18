package app.velor.core.data.repository

import app.cash.turbine.test
import app.velor.core.data.datasource.StatusBarsThemeDataSource
import app.velor.core.domain.enums.Theme
import app.velor.core.testing.BaseTest
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SystemBarsThemeRepositoryImplTest : BaseTest() {

    private val repository = SystemBarsThemeRepositoryImpl(StatusBarsThemeDataSource())

    @Test
    fun `GIVEN no theme set WHEN get status bars theme THEN emits null`() = runTest {
        repository.getStatusBarsTheme().test {
            assertNull(awaitItem())
        }
    }

    @Test
    fun `GIVEN a theme WHEN set status bars theme THEN emits the new theme`() = runTest {
        repository.getStatusBarsTheme().test {
            assertNull(awaitItem())
            repository.setStatusBarsTheme(Theme.DARK)
            assertEquals(Theme.DARK, awaitItem())
        }
    }
}
