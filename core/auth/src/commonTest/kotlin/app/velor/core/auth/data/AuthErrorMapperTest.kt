package app.velor.core.auth.data

import app.velor.contract.error.ApiErrorCode
import app.velor.core.auth.data.mapper.toAuthError
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.network.model.ApiError
import kotlin.test.Test
import kotlin.test.assertIs

class AuthErrorMapperTest {

    private fun map(status: Int, code: ApiErrorCode?) = ApiError.Server(
        httpStatus = status,
        code = code,
        requestId = null,
        details = emptyList(),
        retryAfterSeconds = null,
    ).toAuthError()

    @Test
    fun `server error without a code means the service is unavailable`() {
        listOf(500, 502, 503, 504).forEach { assertIs<AuthError.ServiceUnavailable>(map(it, null)) }
    }

    @Test
    fun `a server that does not answer means the service is unavailable`() {
        assertIs<AuthError.ServiceUnavailable>(ApiError.ServerUnreachable().toAuthError())
    }

    @Test
    fun `no internet is a network error`() {
        assertIs<AuthError.Network>(ApiError.Network().toAuthError())
    }

    @Test
    fun `server error with another code stays unknown`() {
        assertIs<AuthError.Unknown>(map(500, ApiErrorCode.INTERNAL))
    }
}
