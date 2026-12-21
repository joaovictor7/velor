package app.velor.core.domain.model.auth

import kotlin.test.Test
import kotlin.test.assertEquals

class AuthProviderTest {

    @Test
    fun `GIVEN the known ids WHEN mapping THEN the providers are found`() {
        assertEquals(AuthProvider.PASSWORD, AuthProvider.fromId("password"))
        assertEquals(AuthProvider.GOOGLE, AuthProvider.fromId("google.com"))
    }

    @Test
    fun `GIVEN a provider the app does not know WHEN mapping THEN it is OTHER`() {
        assertEquals(AuthProvider.OTHER, AuthProvider.fromId("facebook.com"))
        assertEquals(AuthProvider.OTHER, AuthProvider.fromId("apple.com"))
        assertEquals(AuthProvider.OTHER, AuthProvider.fromId(""))
    }
}
