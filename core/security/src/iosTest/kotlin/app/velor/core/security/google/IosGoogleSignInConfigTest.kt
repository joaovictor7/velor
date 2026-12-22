package app.velor.core.security.google

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class IosGoogleSignInConfigTest {

    private val clientId = "123-abc.apps.googleusercontent.com"
    private val callback = "com.googleusercontent.apps.123-abc"

    @Test
    fun `GIVEN a client id WHEN deriving the callback scheme THEN the dotted parts are reversed in lower case`() {
        assertEquals(callback, googleCallbackScheme("123-ABC.apps.googleusercontent.com"))
    }

    @Test
    fun `GIVEN every setting WHEN resolving THEN the configuration is available`() {
        val config = resolveGoogleSignInConfig(clientId, "web-client", listOf("other", callback))

        assertNotNull(config)
        assertEquals(clientId, config.clientId)
        assertEquals("web-client", config.serverClientId)
    }

    @Test
    fun `GIVEN the scheme differs only in case WHEN resolving THEN the configuration is available`() {
        assertNotNull(resolveGoogleSignInConfig(clientId, "web-client", listOf(callback.uppercase())))
    }

    @Test
    fun `GIVEN no client id in the bundle WHEN resolving THEN Google is unavailable`() {
        assertNull(resolveGoogleSignInConfig(null, "web-client", listOf(callback)))
        assertNull(resolveGoogleSignInConfig("  ", "web-client", listOf(callback)))
    }

    @Test
    fun `GIVEN no web client id WHEN resolving THEN Google is unavailable`() {
        assertNull(resolveGoogleSignInConfig(clientId, null, listOf(callback)))
        assertNull(resolveGoogleSignInConfig(clientId, "", listOf(callback)))
    }

    @Test
    fun `GIVEN the callback scheme is not registered WHEN resolving THEN Google is unavailable`() {
        assertNull(resolveGoogleSignInConfig(clientId, "web-client", emptyList()))
        assertNull(resolveGoogleSignInConfig(clientId, "web-client", listOf("com.googleusercontent.apps.other")))
    }

    @Test
    fun `GIVEN a configuration WHEN printing it THEN the client ids do not appear`() {
        val printed = resolveGoogleSignInConfig(clientId, "web-client", listOf(callback)).toString()

        assertFalse(clientId in printed)
        assertFalse("web-client" in printed)
    }
}
