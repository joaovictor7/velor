package app.velor.shared.di

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.data.background.BackgroundScheduler
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.provider.AuthTokenProvider
import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.RemoteConfigRepository
import app.velor.core.security.biometric.BiometricAvailabilityProvider
import app.velor.shared.presentation.ui.main.viewmodel.MainViewModel
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertNotNull

class WasmModulesResolutionTest {

    @Test
    fun `GIVEN shared and platform modules WHEN resolving the main definitions THEN all of them are created`() {
        val koinApp = koinApplication { modules(sharedModules + platformModules) }
        try {
            val koin = koinApp.koin

            assertNotNull(koin.get<BuildConfigProvider>().buildConfig)
            assertNotNull(koin.get<RemoteConfigRepository>())
            assertNotNull(koin.get<AnalyticSender>())
            assertNotNull(koin.get<AuthRepository>())
            assertNotNull(koin.get<AuthTokenProvider>())
            assertNotNull(koin.get<BackgroundScheduler>())
            assertNotNull(koin.get<BiometricAvailabilityProvider>())
            assertNotNull(koin.get<MainViewModel>())
            assertNotNull(koin.get<IdGenerator>())
            assertNotNull(koin.get<FinanceClock>())
        } finally {
            koinApp.close()
        }
    }
}
