package app.velor.core.security.appcheck

import app.velor.core.testing.BaseTest
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSError
import platform.Foundation.NSLocalizedDescriptionKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class AppCheckTokenExceptionTest : BaseTest() {

    @Test
    fun `GIVEN an SDK error WHEN building the exception THEN only its domain and code are kept`() {
        val error = NSError.errorWithDomain(
            domain = "com.firebase.appCheck",
            code = 4,
            userInfo = mapOf<Any?, Any?>(NSLocalizedDescriptionKey to "request body that must not be reported"),
        )

        val exception = AppCheckTokenException(error)

        assertEquals("App Check token unavailable (domain=com.firebase.appCheck, code=4)", exception.message)
        assertNull(exception.cause)
    }

    @Test
    fun `GIVEN no SDK error WHEN building the exception THEN the message still says there is no token`() {
        val exception = AppCheckTokenException(error = null)

        assertEquals("App Check token unavailable (domain=null, code=null)", exception.message)
    }
}
