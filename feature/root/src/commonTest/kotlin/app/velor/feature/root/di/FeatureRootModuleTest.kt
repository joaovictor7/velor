package app.velor.feature.root.di

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.SignOutUseCase
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinanceStorageAvailability
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.feature.root.presentation.state.RootDatabaseState
import app.velor.feature.root.presentation.ui.root.viewmodel.RootViewModel
import dev.mokkery.MockMode
import dev.mokkery.mock
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails

class FeatureRootModuleTest : BaseTest() {

    private fun koin(hasStorage: Boolean) = koinApplication {
        modules(
            featureRootModule,
            module {
                single<AnalyticSender> { mock(MockMode.autoUnit) }
                single { SignOutUseCase(mock<AuthRepository>(MockMode.autoUnit)) }
                single { FinanceStorageAvailability { hasStorage } }
                single<FinanceClock> { FakeFinanceClock() }
            },
        )
    }.koin

    @Test
    fun `GIVEN a platform without a database WHEN resolving the view model THEN the shell starts ready`() {
        val viewModel = koin(hasStorage = false).get<RootViewModel>()

        assertEquals(RootDatabaseState.Ready, viewModel.uiState.value.database)
    }

    @Test
    fun `GIVEN a platform with a database but no storage bound WHEN resolving the view model THEN it fails`() {
        assertFails { koin(hasStorage = true).get<RootViewModel>() }
    }
}
