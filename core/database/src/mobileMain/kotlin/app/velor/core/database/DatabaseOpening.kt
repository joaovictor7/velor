package app.velor.core.database

import kotlinx.coroutines.CancellationException
import okio.ByteString.Companion.encodeUtf8

sealed interface DatabaseOpenResult {
    class Opened(val database: VelorDatabase) : DatabaseOpenResult

    /** The file exists but cannot be read as a database (wrong key, corrupted or not a database). It is left as is. */
    class Unreadable(val cause: Throwable) : DatabaseOpenResult

    class Failed(val cause: Throwable) : DatabaseOpenResult
}

/** Hash of the user id, so the file name exposes neither the id nor the e-mail and has only safe characters. */
internal fun databaseFileName(userId: String): String {
    require(userId.isNotBlank()) { "userId must not be blank" }
    return "velor-${userId.encodeUtf8().sha256().hex().take(FILE_HASH_LENGTH)}.db"
}

internal suspend fun openChecked(build: () -> VelorDatabase): DatabaseOpenResult {
    var database: VelorDatabase? = null
    return try {
        database = build()
        database.accountDao().countAll()
        DatabaseOpenResult.Opened(database)
    } catch (cancellation: CancellationException) {
        database?.closeQuietly()
        throw cancellation
    } catch (error: Throwable) {
        database?.closeQuietly()
        if (error.isUnreadableFile()) DatabaseOpenResult.Unreadable(error) else DatabaseOpenResult.Failed(error)
    }
}

private fun VelorDatabase.closeQuietly() {
    try {
        close()
    } catch (_: Throwable) {
        return
    }
}

private fun Throwable.isUnreadableFile(): Boolean = generateSequence(this) { it.cause }.any { error ->
    val message = error.message.orEmpty().lowercase()
    UNREADABLE_MARKERS.any { it in message }
}

private val UNREADABLE_MARKERS = listOf("not a database", "malformed", "corrupt")
private const val FILE_HASH_LENGTH = 32
