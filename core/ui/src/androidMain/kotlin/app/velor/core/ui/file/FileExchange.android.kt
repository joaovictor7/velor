package app.velor.core.ui.file

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

private const val SHARE_DIRECTORY = "velor-share"
private const val READ_BUFFER_BYTES = 64 * 1024

fun clearSharedFileCopies(context: Context) {
    File(context.cacheDir, SHARE_DIRECTORY).deleteRecursively()
}

private class CreateDocumentRequest(val fileName: String, val mimeType: String)

private class CreateDocumentContract : ActivityResultContract<CreateDocumentRequest, Uri?>() {
    override fun createIntent(context: Context, input: CreateDocumentRequest) =
        Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(input.mimeType)
            .putExtra(Intent.EXTRA_TITLE, input.fileName)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        intent?.data?.takeIf { resultCode == Activity.RESULT_OK }
}

@Composable
actual fun rememberFileExchange(): FileExchange {
    val context = LocalContext.current
    val exchange = remember(context) { AndroidFileExchange(context) }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { exchange.opened(it) }
    val create = rememberLauncherForActivityResult(CreateDocumentContract()) { exchange.created(it) }
    DisposableEffect(exchange, open, create) {
        exchange.openLauncher = open
        exchange.createLauncher = create
        onDispose {
            exchange.openLauncher = null
            exchange.createLauncher = null
        }
    }
    return exchange
}

private class AndroidFileExchange(private val context: Context) : FileExchange {
    var openLauncher: ManagedActivityResultLauncher<Array<String>, Uri?>? = null
    var createLauncher: ManagedActivityResultLauncher<CreateDocumentRequest, Uri?>? = null
    private var pendingOpen: CompletableDeferred<Uri?>? = null
    private var pendingCreate: CompletableDeferred<Uri?>? = null

    fun opened(uri: Uri?) {
        pendingOpen?.complete(uri)
        pendingOpen = null
    }

    fun created(uri: Uri?) {
        val waiting = pendingCreate
        pendingCreate = null
        waiting?.complete(uri)
    }

    override suspend fun pick(mimeTypes: List<String>, maxBytes: Int): PickResult {
        val launcher = openLauncher ?: return PickResult.Unreadable
        val answer = CompletableDeferred<Uri?>()
        pendingOpen?.cancel()
        pendingOpen = answer
        try {
            launcher.launch(mimeTypes.toTypedArray())
        } catch (_: ActivityNotFoundException) {
            pendingOpen = null
            return PickResult.Unreadable
        }
        val uri = answer.await() ?: return PickResult.Cancelled
        return withContext(Dispatchers.IO) { read(uri, maxBytes) }
    }

    override suspend fun save(fileName: String, mimeType: String, bytes: ByteArray): HandOffResult {
        val launcher = createLauncher ?: return HandOffResult.Failed
        val answer = CompletableDeferred<Uri?>()
        pendingCreate?.cancel()
        pendingCreate = answer
        try {
            launcher.launch(CreateDocumentRequest(fileName, mimeType))
        } catch (_: ActivityNotFoundException) {
            pendingCreate = null
            return HandOffResult.Failed
        }
        val uri = answer.await() ?: return HandOffResult.Cancelled
        return withContext(Dispatchers.IO) {
            var opened = false
            try {
                val stream = context.contentResolver.openOutputStream(uri, "wt")
                    ?: return@withContext HandOffResult.Failed
                opened = true
                stream.use { it.write(bytes) }
                HandOffResult.Done
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (opened) HandOffResult.Incomplete else HandOffResult.Failed
            }
        }
    }

    override suspend fun share(fileName: String, mimeType: String, bytes: ByteArray, anchor: Rect?): HandOffResult {
        clearTemporaryFiles()
        return try {
            val uri = withContext(Dispatchers.IO) {
                val directory = File(context.cacheDir, SHARE_DIRECTORY).apply { mkdirs() }
                val file = File(directory, File(fileName).name).apply { writeBytes(bytes) }
                FileProvider.getUriForFile(context, "${context.packageName}.velor.files", file)
            }
            val send = Intent(Intent.ACTION_SEND)
                .setType(mimeType)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            send.clipData = ClipData.newRawUri(null, uri)
            val chooser = Intent.createChooser(send, null)
            val host = generateSequence(context) { (it as? ContextWrapper)?.baseContext }
                .filterIsInstance<Activity>().firstOrNull()
            if (host != null) {
                host.startActivity(chooser)
            } else {
                context.startActivity(chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            HandOffResult.Done
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            clearTemporaryFiles()
            HandOffResult.Failed
        }
    }

    override fun clearTemporaryFiles() = clearSharedFileCopies(context)

    private fun read(uri: Uri, maxBytes: Int): PickResult = try {
        var name = ""
        var size: Long? = null
        context.contentResolver.query(
            uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }
                    ?.let { name = cursor.getString(it).orEmpty() }
                cursor.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !cursor.isNull(it) }
                    ?.let { size = cursor.getLong(it) }
            }
        }
        val declared = size
        if (declared != null && declared > maxBytes) {
            PickResult.TooLarge(declared)
        } else {
            val input = context.contentResolver.openInputStream(uri)
            if (input == null) {
                PickResult.Unreadable
            } else {
                input.use { stream ->
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(READ_BUFFER_BYTES)
                    var total = 0L
                    while (true) {
                        val count = stream.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > maxBytes) return@use PickResult.TooLarge(null)
                        out.write(buffer, 0, count)
                    }
                    PickResult.Picked(name, out.toByteArray())
                }
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        PickResult.Unreadable
    }
}
