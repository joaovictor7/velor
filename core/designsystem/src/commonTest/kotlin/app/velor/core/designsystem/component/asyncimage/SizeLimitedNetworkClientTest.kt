package app.velor.core.designsystem.component.asyncimage

import coil3.network.NetworkClient
import coil3.network.NetworkHeaders
import coil3.network.NetworkRequest
import coil3.network.NetworkResponse
import coil3.network.NetworkResponseBody
import kotlinx.coroutines.test.runTest
import okio.Buffer
import okio.BufferedSink
import okio.FileSystem
import okio.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SizeLimitedNetworkClientTest {

    private class Body(private val bytes: Int) : NetworkResponseBody {
        override suspend fun writeTo(sink: BufferedSink) {
            repeat(bytes) { sink.writeByte(1) }
        }

        override suspend fun writeTo(fileSystem: FileSystem, path: Path) = Unit

        override fun close() = Unit
    }

    private class Server(private val declaredLength: Long?, private val bytes: Int) : NetworkClient {
        override suspend fun <T> executeRequest(
            request: NetworkRequest,
            block: suspend (response: NetworkResponse) -> T,
        ): T {
            val headers = NetworkHeaders.Builder().apply {
                declaredLength?.let { set("Content-Length", it.toString()) }
            }.build()
            return block(NetworkResponse(code = 200, headers = headers, body = Body(bytes)))
        }
    }

    private suspend fun download(client: NetworkClient): Int =
        client.executeRequest(NetworkRequest("https://x.test/a.png")) {
            val buffer = Buffer()
            it.body?.writeTo(buffer)
            buffer.size.toInt()
        }

    @Test
    fun `an image within the limit is delivered whole`() = runTest {
        assertEquals(100, download(SizeLimitedNetworkClient(Server(100, 100), maxBytes = 1_000)))
    }

    @Test
    fun `an image that declares more than the limit is refused before reading`() = runTest {
        assertFailsWith<ImageTooLargeException> {
            download(SizeLimitedNetworkClient(Server(2_000_000, 10), maxBytes = MAX_IMAGE_BYTES))
        }
    }

    @Test
    fun `an image that exceeds the limit while downloading is refused`() = runTest {
        assertFailsWith<ImageTooLargeException> {
            download(SizeLimitedNetworkClient(Server(declaredLength = null, bytes = 2_000), maxBytes = 1_000))
        }
    }

    @Test
    fun `only https links are loaded`() {
        assertTrue(isHttpsImageUrl("https://logos.test/a.png"))
        assertTrue(isHttpsImageUrl("HTTPS://logos.test/a.png"))
        assertFalse(isHttpsImageUrl("http://logos.test/a.png"))
        assertFalse(isHttpsImageUrl("file:///a.png"))
        assertFalse(isHttpsImageUrl(null))
    }
}
