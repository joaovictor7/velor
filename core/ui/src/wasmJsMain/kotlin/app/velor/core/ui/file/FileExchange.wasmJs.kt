package app.velor.core.ui.file

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect

@Composable
actual fun rememberFileExchange(): FileExchange = remember { UnsupportedFileExchange }

private object UnsupportedFileExchange : FileExchange {
    override suspend fun pick(mimeTypes: List<String>, maxBytes: Int): PickResult = PickResult.Unreadable

    override suspend fun save(fileName: String, mimeType: String, bytes: ByteArray) = HandOffResult.Failed

    override suspend fun share(fileName: String, mimeType: String, bytes: ByteArray, anchor: Rect?) =
        HandOffResult.Failed

    override fun clearTemporaryFiles() = Unit
}
