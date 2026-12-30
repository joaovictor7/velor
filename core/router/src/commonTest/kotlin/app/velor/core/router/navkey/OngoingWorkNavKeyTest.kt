package app.velor.core.router.navkey

import androidx.navigation3.runtime.NavKey
import app.velor.core.router.navkey.settings.ImportDataNavKey
import app.velor.core.router.navkey.settings.SettingsNavKey
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OngoingWorkNavKeyTest {

    @Test
    fun `an import counts as ongoing work and the settings do not`() {
        val import: NavKey = ImportDataNavKey
        val settings: NavKey = SettingsNavKey

        assertTrue(import is OngoingWorkNavKey)
        assertFalse(settings is OngoingWorkNavKey)
    }
}
