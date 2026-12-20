package app.velor.shared.domain.usecase

import app.cash.turbine.test
import app.velor.core.domain.enums.Theme
import app.velor.core.domain.repository.AppPreferencesRepository
import app.velor.core.domain.repository.SystemBarsThemeRepository
import app.velor.core.testing.BaseTest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class GetAppThemeUseCaseTest : BaseTest() {

    private val theme = MutableStateFlow(Theme.AUTO)
    private val statusBarsTheme = MutableStateFlow<Theme?>(null)
    private val useCase = GetAppThemeUseCase(
        appPreferencesRepository = object : AppPreferencesRepository {
            override val theme = this@GetAppThemeUseCaseTest.theme
            override val hideValues = MutableStateFlow(false)

            override suspend fun setTheme(theme: Theme) = Unit

            override suspend fun setHideValues(hidden: Boolean) = Unit
        },
        statusBarsThemeRepository = object : SystemBarsThemeRepository {
            override fun getStatusBarsTheme() = statusBarsTheme

            override fun setStatusBarsTheme(theme: Theme?) = Unit
        },
    )

    @Test
    fun `GIVEN no system bars override WHEN the theme changes THEN the bars follow the chosen theme`() = runTest {
        useCase().test {
            assertEquals(Theme.AUTO, awaitItem().statusBarsTheme)
            theme.value = Theme.DARK
            val dark = awaitItem()
            assertEquals(Theme.DARK, dark.theme)
            assertEquals(Theme.DARK, dark.statusBarsTheme)
        }
    }

    @Test
    fun `GIVEN a system bars override WHEN combining THEN the override wins for the bars only`() = runTest {
        theme.value = Theme.LIGHT
        statusBarsTheme.value = Theme.DARK

        useCase().test {
            val model = awaitItem()
            assertEquals(Theme.LIGHT, model.theme)
            assertEquals(Theme.DARK, model.statusBarsTheme)
        }
    }
}
