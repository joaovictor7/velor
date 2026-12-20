package app.velor.core.designsystem.component.asyncimage

import coil3.network.NetworkClient
import coil3.network.NetworkRequest
import coil3.network.NetworkResponse
import coil3.network.NetworkResponseBody
import okio.Buffer
import okio.BufferedSink
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Sink
import okio.Timeout
import okio.buffer

internal const val MAX_IMAGE_BYTES = 1_048_576L

/** Fails the download of a response larger than [maxBytes], by its declared length or by the bytes received. */
internal class SizeLimitedNetworkClient(
    private val delegate: NetworkClient,
    private val maxBytes: Long = MAX_IMAGE_BYTES,
) : NetworkClient {
    override suspend fun <T> executeRequest(
        request: NetworkRequest,
        block: suspend (response: NetworkResponse) -> T,
    ): T = delegate.executeRequest(request) { response ->
        val declared = response.headers["Content-Length"]?.toLongOrNull()
        if (declared != null && declared > maxBytes) throw ImageTooLargeException(maxBytes)
        block(response.copy(body = response.body?.let { LimitedBody(it, maxBytes) }))
    }
}

internal class ImageTooLargeException(maxBytes: Long) : IOException("Image larger than $maxBytes bytes")

private class LimitedBody(
    private val delegate: NetworkResponseBody,
    private val maxBytes: Long,
) : NetworkResponseBody {
    override suspend fun writeTo(sink: BufferedSink) {
        val limited = LimitedSink(sink, maxBytes).buffer()
        delegate.writeTo(limited)
        limited.flush()
    }

    override suspend fun writeTo(fileSystem: FileSystem, path: Path) {
        fileSystem.write(path) { writeTo(this) }
    }

    override fun close() = delegate.close()
}

private class LimitedSink(private val delegate: Sink, private val maxBytes: Long) : Sink {
    private var written = 0L

    override fun write(source: Buffer, byteCount: Long) {
        written += byteCount
        if (written > maxBytes) throw ImageTooLargeException(maxBytes)
        delegate.write(source, byteCount)
    }

    override fun flush() = delegate.flush()

    override fun timeout(): Timeout = delegate.timeout()

    override fun close() = delegate.close()
}
