package app.velor.shared.di

import androidx.lifecycle.SavedStateHandle
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.data.background.BackgroundScheduler
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.usecase.SeedDefaultCategoriesUseCase
import app.velor.core.domain.provider.AppCheckTokenProvider
import app.velor.core.domain.provider.AuthTokenProvider
import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.KeepSignedInRepository
import app.velor.core.security.biometric.BiometricAvailabilityProvider
import app.velor.shared.presentation.ui.main.viewmodel.MainViewModel
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

class IosModulesResolutionTest {

    @Test
    fun `GIVEN shared and platform modules WHEN resolving the main definitions THEN all of them are created`() {
        val koinApp = koinApplication { modules(sharedModules + platformModules) }
        try {
            val koin = koinApp.koin

            assertNotNull(koin.get<BuildConfigProvider>().buildConfig)
            assertNotNull(koin.get<AnalyticSender>())
            assertNotNull(koin.get<AuthRepository>())
            assertFalse(koin.get<KeepSignedInRepository>().isAvailable)
            assertNotNull(koin.get<AuthTokenProvider>())
            assertNotNull(koin.get<AppCheckTokenProvider>())
            assertNotNull(koin.get<BackgroundScheduler>())
            assertNotNull(koin.get<BiometricAvailabilityProvider>())
            assertNotNull(koin.get<MainViewModel> { parametersOf(SavedStateHandle()) })
            assertNotNull(koin.get<IdGenerator>())
            assertNotNull(koin.get<FinanceClock>())
            assertNotNull(koin.get<FinanceStorage>())
            assertNotNull(koin.get<FinancialAccountRepository>())
            assertNotNull(koin.get<CategoryRepository>())
            assertNotNull(koin.get<FinancialTransactionRepository>())
            assertNotNull(koin.get<TransactionSeriesRepository>())
            assertNotNull(koin.get<SeedDefaultCategoriesUseCase>())
        } finally {
            koinApp.close()
        }
    }
}
