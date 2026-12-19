package app.velor.core.database

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSFileManager
import platform.Foundation.NSData
import platform.Foundation.create
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class IosFinanceDatabaseTest : FinanceDatabaseContract() {

    private val directory = NSTemporaryDirectory() + "velor-db-${NSUUID().UUIDString}"

    override suspend fun open(userId: String) = openUserDatabaseIn(directory, userId)

    override suspend fun openUnreadable(): DatabaseOpenResult {
        openUserDatabaseIn(directory, "garbage").let { (it as? DatabaseOpenResult.Opened)?.database?.close() }
        val path = "$directory/${databaseFileName("garbage")}"
        val garbage = "this is not a sqlite database, only text".repeat(200)
        val bytes = garbage.encodeToByteArray()
        val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        check(NSFileManager.defaultManager.createFileAtPath(path, data, null))
        val result = openUserDatabaseIn(directory, "garbage")
        check(NSFileManager.defaultManager.fileExistsAtPath(path)) { "unreadable file must be kept" }
        deleteFiles(listOf("garbage"))
        return result
    }

    override fun fileExists(userId: String) =
        NSFileManager.defaultManager.fileExistsAtPath("$directory/${databaseFileName(userId)}")

    override fun deleteFiles(userIds: List<String>) {
        userIds.forEach { id ->
            listOf("", "-wal", "-shm").forEach { suffix ->
                NSFileManager.defaultManager.removeItemAtPath("$directory/${databaseFileName(id)}$suffix", null)
            }
        }
    }

    override fun preserve(userId: String, label: String) = preserveUserDatabaseIn(directory, userId, label)

    override fun preservedFileHasContent(userId: String, label: String): Boolean {
        val path = "$directory/${preservedDatabaseFileName(userId, label)}"
        return (NSFileManager.defaultManager.contentsAtPath(path)?.length ?: 0UL) > 0UL
    }

    override fun deletePreserved(userId: String, label: String) {
        val path = "$directory/${preservedDatabaseFileName(userId, label)}"
        listOf("", "-wal", "-shm").forEach { NSFileManager.defaultManager.removeItemAtPath(path + it, null) }
    }
}
