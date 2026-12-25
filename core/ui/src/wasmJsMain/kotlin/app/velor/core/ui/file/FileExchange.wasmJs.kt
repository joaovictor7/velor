@file:OptIn(ExperimentalWasmJsInterop::class)

package app.velor.core.ui.file

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.js.ExperimentalWasmJsInterop

private const val URL_REVOKE_DELAY_MILLIS = 60_000

@Composable
actual fun rememberFileExchange(): FileExchange = BrowserFileExchange

private object BrowserFileExchange : FileExchange {
    override val canShare = false

    override suspend fun pick(mimeTypes: List<String>, maxBytes: Int): PickResult {
        val chosen = try {
            chooseFile(mimeTypes.joinToString(","))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            return PickResult.Unreadable
        }
        return readChosenFile(chosen, maxBytes)
    }

    override suspend fun save(fileName: String, mimeType: String, bytes: ByteArray): HandOffResult = try {
        download(fileName, mimeType, bytes.toJsBytes(), URL_REVOKE_DELAY_MILLIS)
        HandOffResult.Done
    } catch (_: Throwable) {
        HandOffResult.Failed
    }

    override suspend fun share(fileName: String, mimeType: String, bytes: ByteArray, anchor: Rect?) =
        save(fileName, mimeType, bytes)

    override fun clearTemporaryFiles() = Unit
}

internal suspend fun chooseFile(accept: String): JsAny? {
    // Without a recent gesture the browser drops the click and never answers the input.
    if (lacksUserGesture()) return null
    return suspendCancellableCoroutine { waiting ->
        val input = openFileDialog(accept) { waiting.resume(it) }
        waiting.invokeOnCancellation { removeElement(input) }
    }
}

private fun lacksUserGesture(): Boolean =
    js("Boolean(navigator.userActivation && !navigator.userActivation.isActive)")

internal suspend fun readChosenFile(file: JsAny?, maxBytes: Int): PickResult {
    if (file == null) return PickResult.Cancelled
    return try {
        val size = fileSize(file)
        if (size > maxBytes) {
            PickResult.TooLarge(size.toLong())
        } else {
            PickResult.Picked(fileName(file), readJsBytes(file).toByteArray())
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Throwable) {
        PickResult.Unreadable
    }
}

private suspend fun readJsBytes(file: JsAny): JsAny = suspendCancellableCoroutine { waiting ->
    readBuffer(
        file,
        onRead = { waiting.resume(it) },
        onError = { waiting.resumeWithException(IllegalStateException("Unreadable file")) },
    )
}

private fun JsAny.toByteArray() = ByteArray(byteCount(this)) { byteAt(this, it) }

private fun ByteArray.toJsBytes(): JsAny {
    val copy = newBytes(size)
    for (index in indices) setByte(copy, index, this[index])
    return copy
}

private fun openFileDialog(accept: String, onDone: (JsAny?) -> Unit): JsAny = js(
    """{
        const input = document.createElement('input');
        input.type = 'file';
        input.accept = accept;
        input.hidden = true;
        const done = (file) => { input.remove(); onDone(file); };
        input.addEventListener('change', () => done(input.files[0] || null), { once: true });
        input.addEventListener('cancel', () => done(null), { once: true });
        document.body.appendChild(input);
        input.click();
        return input;
    }""",
)

private fun removeElement(element: JsAny): Unit = js("element.remove()")

private fun fileName(file: JsAny): String = js("file.name")

private fun fileSize(file: JsAny): Double = js("file.size")

private fun readBuffer(file: JsAny, onRead: (JsAny) -> Unit, onError: () -> Unit): Unit =
    js("{ file.arrayBuffer().then((buffer) => onRead(new Int8Array(buffer)), () => onError()); }")

private fun newBytes(size: Int): JsAny = js("new Int8Array(size)")

private fun setByte(bytes: JsAny, index: Int, value: Byte): Unit = js("{ bytes[index] = value; }")

private fun byteCount(bytes: JsAny): Int = js("bytes.length")

private fun byteAt(bytes: JsAny, index: Int): Byte = js("bytes[index]")

private fun download(fileName: String, mimeType: String, content: JsAny, revokeAfterMillis: Int): Unit = js(
    """{
        const url = URL.createObjectURL(new Blob([content], { type: mimeType }));
        const link = document.createElement('a');
        link.href = url;
        link.download = fileName;
        link.hidden = true;
        document.body.appendChild(link);
        link.click();
        link.remove();
        setTimeout(() => URL.revokeObjectURL(url), revokeAfterMillis);
    }""",
)
