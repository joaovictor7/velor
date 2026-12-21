package app.velor.core.security.google

import app.velor.core.domain.model.auth.GoogleCredentialResult
import app.velor.core.domain.model.auth.GoogleNonce
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class GoogleButtonSupportTest {

    private val nonce = GoogleNonce(raw = "raw-nonce", hashed = "hashed-nonce")

    private fun token(payload: String): String {
        val encode = { text: String ->
            Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(text.encodeToByteArray())
        }
        return "${encode("""{"alg":"RS256"}""")}.${encode(payload)}.signature"
    }

    @Test
    fun `GIVEN a narrow or wide space WHEN sizing the button THEN the width stays between 200 and 400`() {
        assertEquals(200, googleButtonWidth(120f))
        assertEquals(312, googleButtonWidth(312.7f))
        assertEquals(400, googleButtonWidth(900f))
    }

    @Test
    fun `GIVEN the app theme WHEN choosing the button theme THEN dark gets the black one`() {
        assertEquals("filled_black", googleButtonTheme(true))
        assertEquals("outline", googleButtonTheme(false))
    }

    @Test
    fun `GIVEN a language tag WHEN choosing the button locale THEN it uses an underscore`() {
        assertEquals("pt_BR", googleButtonLocale("pt-BR"))
        assertEquals("en", googleButtonLocale("en"))
    }

    @Test
    fun `GIVEN an id token WHEN reading its nonce THEN the claim comes back`() {
        assertEquals("hashed-nonce", googleIdTokenNonce(token("""{"nonce":"hashed-nonce","sub":"1"}""")))
    }

    @Test
    fun `GIVEN a token without nonce or malformed WHEN reading its nonce THEN it is null`() {
        assertNull(googleIdTokenNonce(token("""{"sub":"1"}""")))
        assertNull(googleIdTokenNonce("not-a-token"))
        assertNull(googleIdTokenNonce("a.%%%.c"))
        assertNull(googleIdTokenNonce("a.${Base64.UrlSafe.encode("not json".encodeToByteArray())}.c"))
    }

    @Test
    fun `GIVEN a token issued for the current nonce WHEN mapping THEN it succeeds with the raw nonce`() {
        val result = googleCredentialResult(token("""{"nonce":"hashed-nonce"}"""), nonce)

        val success = assertIs<GoogleCredentialResult.Success>(result)
        assertEquals("raw-nonce", success.nonce)
    }

    @Test
    fun `GIVEN a token issued for another nonce WHEN mapping THEN it is a failure`() {
        assertIs<GoogleCredentialResult.Failure>(googleCredentialResult(token("""{"nonce":"older"}"""), nonce))
        assertIs<GoogleCredentialResult.Failure>(googleCredentialResult(token("""{"sub":"1"}"""), nonce))
    }

    @Test
    fun `GIVEN no credential WHEN mapping THEN it is a failure`() {
        assertIs<GoogleCredentialResult.Failure>(googleCredentialResult(null, nonce))
        assertIs<GoogleCredentialResult.Failure>(googleCredentialResult(" ", nonce))
    }
}
