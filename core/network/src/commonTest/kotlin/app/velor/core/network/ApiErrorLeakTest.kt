package app.velor.core.network

import app.velor.core.network.model.ApiError
import app.velor.core.network.model.ApiFieldError
import kotlin.test.Test
import kotlin.test.assertFalse

class ApiErrorLeakTest {

    @Test
    fun `a server error exposes neither the sent token nor the field details`() {
        val error = ApiError.Server(
            httpStatus = 401,
            code = null,
            requestId = "req-1",
            details = listOf(ApiFieldError(field = "field $DETAIL", code = "code $DETAIL")),
            retryAfterSeconds = null,
            retryable = false,
            sentBearerToken = TOKEN,
        )

        val texts = listOf(error.message.orEmpty(), error.toString(), error.stackTraceToString())

        assertFalse(texts.any { TOKEN in it || DETAIL in it })
    }

    private companion object {
        const val TOKEN = "TOKEN-MARKER-55"
        const val DETAIL = "DETAIL-MARKER-56"
    }
}
