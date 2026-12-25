package app.velor.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.request.get
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

class FetchFailureTest {

    private fun client(failure: Throwable) = HttpClient(MockEngine { throw failure }) { convertFetchFailures() }

    @Test
    fun `GIVEN a rejected fetch THEN it is a connection failure`() = runTest {
        assertFailsWith<IOException> { client(Error("Fail to fetch")).get("http://bff.test") }
    }

    @Test
    fun `GIVEN another error THEN it goes through`() = runTest {
        val error = assertFailsWith<Error> { client(Error("boom")).get("http://bff.test") }

        assertEquals("boom", error.message)
    }
}
