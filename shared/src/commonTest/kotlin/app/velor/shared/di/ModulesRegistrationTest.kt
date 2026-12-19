package app.velor.shared.di

import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertNotNull

class ModulesRegistrationTest {

    @Test
    fun `GIVEN the shared and platform modules WHEN loading without overrides THEN no registration replaces another`() {
        val koinApp = koinApplication {
            allowOverride(false)
            modules(sharedModules + platformModules)
        }
        try {
            assertNotNull(koinApp.koin)
        } finally {
            koinApp.close()
        }
    }
}
