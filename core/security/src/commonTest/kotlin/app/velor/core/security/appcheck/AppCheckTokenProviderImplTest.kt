package app.velor.core.security.appcheck

import app.velor.core.common.provider.FirebaseAvailability
import app.velor.core.testing.BaseTest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame

class AppCheckTokenProviderImplTest : BaseTest() {

    private val requests = mutableListOf<Boolean>()

    private fun provider(isFirebaseAvailable: Boolean = true, source: AppCheckTokenSource = recordingSource()) =
        AppCheckTokenProviderImpl(
            object : FirebaseAvailability {
                override val isAvailable = isFirebaseAvailable
            },
            source,
        )

    private fun recordingSource() = AppCheckTokenSource { forceRefresh ->
        requests += forceRefresh
        "token"
    }

    @Test
    fun `GIVEN no Firebase app WHEN asking for a token THEN there is none and the source is not called`() = runTest {
        val provider = provider(isFirebaseAvailable = false)

        assertNull(provider.getToken(forceRefresh = false))
        assertNull(provider.getToken(forceRefresh = true))
        assertEquals(emptyList(), requests)
    }

    @Test
    fun `GIVEN a Firebase app WHEN asking for a token THEN the refresh flag reaches the source`() = runTest {
        val provider = provider()

        assertEquals("token", provider.getToken(forceRefresh = false))
        assertEquals("token", provider.getToken(forceRefresh = true))
        assertEquals(listOf(false, true), requests)
    }

    @Test
    fun `GIVEN a source that fails WHEN asking for a token THEN the failure reaches the caller`() = runTest {
        val failure = IllegalStateException("attestation failed")
        val provider = provider(source = { throw failure })

        val thrown = assertFailsWith<IllegalStateException> { provider.getToken(forceRefresh = false) }

        assertSame(failure, thrown)
    }

    @Test
    fun `GIVEN a cancelled request WHEN asking for a token THEN the cancellation is not swallowed`() = runTest {
        val provider = provider(source = { throw CancellationException("gave up waiting") })

        assertFailsWith<CancellationException> { provider.getToken(forceRefresh = false) }
    }
}
