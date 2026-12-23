package app.velor.core.database

import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

private val SIDE_FILE_SUFFIXES = listOf("-wal", "-shm", "-journal")
private val LABEL_PATTERN = Regex("[A-Za-z0-9_-]+")
private const val DATABASE_EXTENSION = ".db"

internal expect val databaseFileSystem: FileSystem

internal fun databaseFileExists(file: Path): Boolean = databaseFileSystem.exists(file)

internal fun preservedDatabaseFileName(userId: String, label: String): String {
    require(LABEL_PATTERN.matches(label)) { "label has unsafe characters" }
    return databaseFileName(userId).removeSuffix(DATABASE_EXTENSION) + ".unreadable-$label" + DATABASE_EXTENSION
}

/**
 * Moves the database file and its `-wal`, `-shm` and `-journal` files to the preserved name for [label], the main
 * file last. Nothing is deleted or overwritten: it fails when a preserved file already exists.
 */
internal fun preserveDatabaseFiles(file: Path, userId: String, label: String) {
    val preserved = checkNotNull(file.parent).resolve(preservedDatabaseFileName(userId, label))
    val moves = SIDE_FILE_SUFFIXES.map { "$file$it".toPath() to "$preserved$it".toPath() } + (file to preserved)
    check(moves.none { databaseFileSystem.exists(it.second) }) { "A preserved database already exists" }
    moves.filter { databaseFileSystem.exists(it.first) }.forEach { databaseFileSystem.atomicMove(it.first, it.second) }
}

internal fun deleteDatabaseFiles(file: Path, userId: String) {
    val system = databaseFileSystem
    val directory = file.parent
    val preservedPrefix = databaseFileName(userId).removeSuffix(DATABASE_EXTENSION) + ".unreadable-"
    val preserved = if (directory != null && system.exists(directory)) {
        system.list(directory).filter { it.name.startsWith(preservedPrefix) }
    } else {
        emptyList()
    }
    (preserved + file + SIDE_FILE_SUFFIXES.map { "$file$it".toPath() }).forEach { system.delete(it, mustExist = false) }
}
