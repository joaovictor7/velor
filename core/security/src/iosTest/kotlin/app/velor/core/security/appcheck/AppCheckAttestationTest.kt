package app.velor.core.security.appcheck

import app.velor.core.domain.enums.Flavor
import app.velor.core.testing.BaseTest
import kotlin.test.Test
import kotlin.test.assertEquals

class AppCheckAttestationTest : BaseTest() {

    @Test
    fun `GIVEN the develop flavor WHEN choosing the attestation THEN it is the debug one`() {
        assertEquals(AppCheckAttestation.DEBUG, AppCheckAttestation.of(Flavor.DEVELOP))
    }

    @Test
    fun `GIVEN the production flavor WHEN choosing the attestation THEN it is App Attest`() {
        assertEquals(AppCheckAttestation.APP_ATTEST, AppCheckAttestation.of(Flavor.PRODUCTION))
    }
}
