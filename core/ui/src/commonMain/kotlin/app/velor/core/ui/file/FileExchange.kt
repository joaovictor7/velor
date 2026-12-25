package app.velor.core.ui.file

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect

sealed interface PickResult {
    class Picked(val name: String, val bytes: ByteArray) : PickResult {
        override fun toString() = "Picked(size=${bytes.size})"
    }

    data class TooLarge(val sizeBytes: Long?) : PickResult

    data object Cancelled : PickResult

    data object Unreadable : PickResult
}

/** [Incomplete]: writing started and failed, so the chosen file may be empty or cut short. */
enum class HandOffResult { Done, Cancelled, Failed, Incomplete }

/**
 * Opens and hands off whole files through the system, with no storage permission. Content never reaches a log.
 * Call it from the main thread; every temporary copy it makes is removed by [clearTemporaryFiles] and after use.
 */
interface FileExchange {
    /** False where the system has no share sheet for files, so the action is not offered. */
    val canShare: Boolean get() = true

    /** Reads the chosen file, refusing anything above [maxBytes] without reading the rest. */
    suspend fun pick(mimeTypes: List<String>, maxBytes: Int): PickResult

    /** Lets the person choose where to save [bytes]. */
    suspend fun save(fileName: String, mimeType: String, bytes: ByteArray): HandOffResult

    /** Opens the share sheet with [bytes] as a file; [anchor] (window pixels) is where a tablet popover points. */
    suspend fun share(fileName: String, mimeType: String, bytes: ByteArray, anchor: Rect? = null): HandOffResult

    fun clearTemporaryFiles()
}

@Composable
expect fun rememberFileExchange(): FileExchange
