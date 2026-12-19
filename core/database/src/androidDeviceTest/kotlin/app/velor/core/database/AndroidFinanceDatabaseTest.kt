package app.velor.core.database

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AndroidFinanceDatabaseTest : FinanceDatabaseContract() {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val key = "test-only-fixed-key-0123456789ab".toByteArray()
    private val wrongKey = "test-only-wrong-key-0123456789ab".toByteArray()

    override suspend fun open(userId: String) = openUserDatabase(context, userId, key)

    override suspend fun openUnreadable(): DatabaseOpenResult {
        val user = "wrong-key-user"
        val first = openUserDatabase(context, user, key)
        (first as DatabaseOpenResult.Opened).database.close()
        val result = openUserDatabase(context, user, wrongKey)
        assertTrue(context.getDatabasePath(databaseFileName(user)).exists(), "unreadable file must be kept")
        deleteFiles(listOf(user))
        return result
    }

    override fun fileExists(userId: String) = context.getDatabasePath(databaseFileName(userId)).exists()

    override fun deleteFiles(userIds: List<String>) {
        userIds.forEach { context.deleteDatabase(databaseFileName(it)) }
    }

    override fun preserve(userId: String, label: String) = preserveUserDatabase(context, userId, label)

    override fun preservedFileHasContent(userId: String, label: String) =
        context.getDatabasePath(preservedDatabaseFileName(userId, label)).length() > 0

    override fun deletePreserved(userId: String, label: String) {
        context.deleteDatabase(preservedDatabaseFileName(userId, label))
    }

    @Test
    fun fileIsEncryptedWithNoPlainTextEvenWhileOpen() = kotlinx.coroutines.test.runTest {
        val user = "encrypted-user"
        val db = (openUserDatabase(context, user, key) as DatabaseOpenResult.Opened).database
        db.accountDao().upsert(
            app.velor.core.database.entity.AccountEntity(
                id = "a1", name = "Visible Name", sigla = "VN", kind = "CHECKING", currency = "BRL",
                openingBalanceCents = 0, openingDate = "2026-01-01", includeInTotal = true,
                settleInstallmentsFrom = null, archivedAt = null, createdAt = 1, updatedAt = 1,
            ),
        )
        val file = context.getDatabasePath(databaseFileName(user))
        val wal = java.io.File(file.path + "-wal")
        listOf(file, wal).filter { it.exists() }.forEach {
            val text = String(it.readBytes(), Charsets.ISO_8859_1)
            assertFalse(text.contains("Visible Name") || text.contains("SQLite format 3") || text.contains("accounts"))
        }
        db.close()
        assertNotEquals("SQLite format 3", String(file.readBytes().copyOf(15), Charsets.ISO_8859_1))
        deleteFiles(listOf(user))
    }
}
