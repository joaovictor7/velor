package app.velor.core.security.appcheck

import app.velor.core.domain.enums.Flavor
import app.velor.core.testing.BaseTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WebAttestationTest : BaseTest() {

    @Test
    fun `GIVEN develop with a site key WHEN choosing the attestation THEN it keeps the key in debug mode`() {
        assertEquals(WebAttestation(siteKey = "site-key", debug = true), webAttestation(Flavor.DEVELOP, "site-key"))
    }

    @Test
    fun `GIVEN develop without a site key WHEN choosing the attestation THEN it is debug only`() {
        val debugOnly = WebAttestation(siteKey = null, debug = true)

        assertEquals(debugOnly, webAttestation(Flavor.DEVELOP, null))
        assertEquals(debugOnly, webAttestation(Flavor.DEVELOP, "  "))
    }

    @Test
    fun `GIVEN production with a site key WHEN choosing the attestation THEN debug stays off`() {
        assertEquals(WebAttestation(siteKey = "site-key", debug = false), webAttestation(Flavor.PRODUCTION, "site-key"))
    }

    @Test
    fun `GIVEN production without a site key WHEN choosing the attestation THEN there is none`() {
        assertNull(webAttestation(Flavor.PRODUCTION, null))
        assertNull(webAttestation(Flavor.PRODUCTION, ""))
        assertNull(webAttestation(Flavor.PRODUCTION, "  "))
    }
}
