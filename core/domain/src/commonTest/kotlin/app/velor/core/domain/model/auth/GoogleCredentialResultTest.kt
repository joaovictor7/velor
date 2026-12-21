package app.velor.core.domain.model.auth

import kotlin.test.Test
import kotlin.test.assertFalse

class GoogleCredentialResultTest {

    @Test
    fun `GIVEN a credential WHEN printing it THEN neither the token nor the nonce appear`() {
        val success = GoogleCredentialResult.Success(idToken = "token-value", nonce = "nonce-value")
        val nonce = GoogleNonce(raw = "nonce-value", hashed = "hashed-value")

        val printed = "$success $nonce"

        assertFalse("token-value" in printed)
        assertFalse("nonce-value" in printed)
        assertFalse("hashed-value" in printed)
    }
}
