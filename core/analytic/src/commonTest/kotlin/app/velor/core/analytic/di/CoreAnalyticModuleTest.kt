package app.velor.core.analytic.di

import app.velor.core.analytic.datasource.AnalyticsDataSource
import app.velor.core.analytic.datasource.NoOpAnalyticsDataSource
import app.velor.core.common.provider.FirebaseAvailability
import app.velor.core.testing.BaseTest
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertIs

class CoreAnalyticModuleTest : BaseTest() {

    @Test
    fun `GIVEN firebase unavailable WHEN resolving analytics data source THEN returns the no-op implementation`() {
        val koin = koinApplication {
            modules(
                module { single<FirebaseAvailability> { UnavailableFirebase } },
                coreAnalyticModule,
            )
        }.koin

        assertIs<NoOpAnalyticsDataSource>(koin.get<AnalyticsDataSource>())
    }

    private object UnavailableFirebase : FirebaseAvailability {
        override val isAvailable = false
    }
}
