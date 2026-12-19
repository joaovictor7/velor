package app.velor.core.ui.file

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfURL
import platform.Foundation.writeToFile
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIScreen
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController
import platform.UniformTypeIdentifiers.UTTypeData
import platform.UniformTypeIdentifiers.UTTypeZIP
import platform.darwin.NSObject
import platform.posix.memcpy
import kotlin.coroutines.resume

private const val EXPORT_DIRECTORY = "velor-exports"

@Composable
actual fun rememberFileExchange(): FileExchange = remember { IosFileExchange() }

private class PickerDelegate(private val onFinish: (List<*>?) -> Unit) : NSObject(), UIDocumentPickerDelegateProtocol {
    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) =
        onFinish(didPickDocumentsAtURLs)

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) = onFinish(null)
}

@OptIn(ExperimentalForeignApi::class)
private class IosFileExchange : FileExchange {
    private var delegate: PickerDelegate? = null

    override suspend fun pick(mimeTypes: List<String>, maxBytes: Int): PickResult =
        suspendCancellableCoroutine { continuation ->
            val presenter = topViewController()
            if (presenter == null) {
                continuation.resume(PickResult.Unreadable)
                return@suspendCancellableCoroutine
            }
            val types = listOfNotNull(UTTypeZIP, UTTypeData)
            val picker = UIDocumentPickerViewController(forOpeningContentTypes = types, asCopy = false)
            val picked = PickerDelegate { urls ->
                delegate = null
                val url = urls?.firstOrNull() as? NSURL
                continuation.resumeOnce(if (url == null) PickResult.Cancelled else read(url, maxBytes))
            }
            delegate = picked
            picker.delegate = picked
            continuation.invokeOnCancellation {
                delegate = null
                picker.dismissViewControllerAnimated(false, completion = null)
            }
            presenter.presentViewController(picker, animated = true, completion = null)
        }

    override suspend fun save(fileName: String, mimeType: String, bytes: ByteArray): HandOffResult =
        suspendCancellableCoroutine { continuation ->
            val presenter = topViewController()
            val url = writeTemporary(fileName, bytes)
            if (presenter == null || url == null) {
                clearTemporaryFiles()
                continuation.resume(HandOffResult.Failed)
                return@suspendCancellableCoroutine
            }
            val picker = UIDocumentPickerViewController(forExportingURLs = listOf(url), asCopy = true)
            val picked = PickerDelegate { urls ->
                delegate = null
                clearTemporaryFiles()
                continuation.resumeOnce(if (urls == null) HandOffResult.Cancelled else HandOffResult.Done)
            }
            delegate = picked
            picker.delegate = picked
            continuation.invokeOnCancellation {
                delegate = null
                clearTemporaryFiles()
                picker.dismissViewControllerAnimated(false, completion = null)
            }
            presenter.presentViewController(picker, animated = true, completion = null)
        }

    override suspend fun share(fileName: String, mimeType: String, bytes: ByteArray, anchor: Rect?): HandOffResult =
        suspendCancellableCoroutine { continuation ->
            val presenter = topViewController()
            val url = writeTemporary(fileName, bytes)
            if (presenter == null || url == null) {
                clearTemporaryFiles()
                continuation.resume(HandOffResult.Failed)
                return@suspendCancellableCoroutine
            }
            val sheet = UIActivityViewController(activityItems = listOf(url), applicationActivities = null)
            sheet.completionWithItemsHandler = { _, completed, _, _ ->
                clearTemporaryFiles()
                continuation.resumeOnce(if (completed) HandOffResult.Done else HandOffResult.Cancelled)
            }
            sheet.popoverPresentationController?.let { popover ->
                popover.sourceView = presenter.view
                val scale = UIScreen.mainScreen.scale
                val bounds = presenter.view.bounds.useContents { size.width to size.height }
                popover.sourceRect = if (anchor != null) {
                    CGRectMake(
                        anchor.left / scale, anchor.top / scale, anchor.width / scale, anchor.height / scale,
                    )
                } else {
                    CGRectMake(bounds.first / 2, bounds.second, 0.0, 0.0)
                }
            }
            continuation.invokeOnCancellation {
                clearTemporaryFiles()
                sheet.dismissViewControllerAnimated(false, completion = null)
            }
            presenter.presentViewController(sheet, animated = true, completion = null)
        }

    override fun clearTemporaryFiles() {
        NSFileManager.defaultManager.removeItemAtPath(temporaryDirectory(), error = null)
    }

    private fun temporaryDirectory() = NSTemporaryDirectory().trimEnd('/') + "/" + EXPORT_DIRECTORY

    private fun writeTemporary(fileName: String, bytes: ByteArray): NSURL? {
        val directory = temporaryDirectory()
        val manager = NSFileManager.defaultManager
        manager.removeItemAtPath(directory, error = null)
        manager.createDirectoryAtPath(directory, withIntermediateDirectories = true, attributes = null, error = null)
        val path = directory + "/" + fileName.substringAfterLast('/')
        val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        return if (data.writeToFile(path, atomically = true)) NSURL.fileURLWithPath(path) else null
    }

    private fun read(url: NSURL, maxBytes: Int): PickResult {
        val scoped = url.startAccessingSecurityScopedResource()
        try {
            val path = url.path ?: return PickResult.Unreadable
            val size = (NSFileManager.defaultManager.attributesOfItemAtPath(path, null)?.get(NSFileSize) as? NSNumber)
                ?.longLongValue
            if (size != null && size > maxBytes) return PickResult.TooLarge(size)
            val data = NSData.dataWithContentsOfURL(url) ?: return PickResult.Unreadable
            val length = data.length.toLong()
            if (length > maxBytes) return PickResult.TooLarge(length)
            val bytes = ByteArray(length.toInt())
            if (bytes.isNotEmpty()) {
                bytes.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
            }
            return PickResult.Picked(url.lastPathComponent.orEmpty(), bytes)
        } finally {
            if (scoped) url.stopAccessingSecurityScopedResource()
        }
    }

    private fun topViewController(): UIViewController? {
        @Suppress("DEPRECATION")
        var top = UIApplication.sharedApplication.keyWindow?.rootViewController
        while (top?.presentedViewController != null) top = top.presentedViewController
        return top
    }
}

private fun <T> CancellableContinuation<T>.resumeOnce(value: T) {
    if (isActive) resume(value)
}
