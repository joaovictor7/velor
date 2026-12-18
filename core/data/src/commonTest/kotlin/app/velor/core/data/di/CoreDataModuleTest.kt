package app.velor.core.data.di

import app.velor.core.common.provider.FirebaseAvailability
import app.velor.core.data.repository.NoOpRemoteConfigRepository
import app.velor.core.domain.repository.RemoteConfigRepository
import app.velor.core.testing.BaseTest
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertIs

class CoreDataModuleTest : BaseTest() {

    @Test
    fun `GIVEN firebase unavailable WHEN resolving remote config repository THEN returns the no-op implementation`() {
        val koin = koinApplication {
            modules(
                coreDataModule,
                module { single<FirebaseAvailability> { UnavailableFirebase } },
            )
        }.koin

        assertIs<NoOpRemoteConfigRepository>(koin.get<RemoteConfigRepository>())
    }

    private object UnavailableFirebase : FirebaseAvailability {
        override val isAvailable = false
    }
}
