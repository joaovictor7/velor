package app.velor.core.network.util

import app.velor.core.common.provider.NetworkProvider
import app.velor.core.network.model.ApiError
import app.velor.core.testing.BaseTest
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertFailsWith

class ApiHandlerUtilsTest : BaseTest() {

    private fun handler(connected: Boolean) = ApiHandlerUtils(object : NetworkProvider {
        override val internetIsConnected = connected
    })

    @Test
    fun `a timeout without internet is a network error`() = runTest {
        assertFailsWith<ApiError.Network> {
            handler(connected = false).errorHandler { throw HttpRequestTimeoutException("http://bff.test", 1) }
        }
    }

    @Test
    fun `a timeout with internet means the server did not answer`() = runTest {
        assertFailsWith<ApiError.ServerUnreachable> {
            handler(connected = true).errorHandler { throw HttpRequestTimeoutException("http://bff.test", 1) }
        }
    }

    @Test
    fun `an io failure without internet is a network error`() = runTest {
        assertFailsWith<ApiError.Network> {
            handler(connected = false).errorHandler { throw IOException("down") }
        }
    }

    @Test
    fun `an io failure with internet means the server did not answer`() = runTest {
        assertFailsWith<ApiError.ServerUnreachable> {
            handler(connected = true).errorHandler { throw IOException("down") }
        }
    }
}
