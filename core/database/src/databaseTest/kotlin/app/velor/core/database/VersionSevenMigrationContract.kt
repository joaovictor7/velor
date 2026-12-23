package app.velor.core.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.execSQL
import app.velor.core.database.entity.SyncStateEntity
import app.velor.core.database.entity.TransactionEntity
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val VERSION_7_SCHEMA = listOf(
    "CREATE TABLE IF NOT EXISTS `accounts` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `sigla` TEXT NOT NULL, `kind` TEXT NOT NULL, `currency` TEXT NOT NULL, `opening_balance_cents` INTEGER NOT NULL, `opening_date` TEXT NOT NULL, `include_in_total` INTEGER NOT NULL, `settle_installments_from` TEXT, `institution_ispb` TEXT, `statement_closing_day` INTEGER, `archived_at` INTEGER, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `deleted_at` INTEGER, `version` INTEGER NOT NULL, `pending_seq` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))",
    "CREATE TABLE IF NOT EXISTS `categories` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `sigla` TEXT NOT NULL, `flow` TEXT NOT NULL, `system_key` TEXT, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `deleted_at` INTEGER, `version` INTEGER NOT NULL, `icon` TEXT, `pending_seq` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))",
    "CREATE TABLE IF NOT EXISTS `transactions` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `amount_cents` INTEGER NOT NULL, `date` TEXT NOT NULL, `settled_on` TEXT, `account_id` TEXT NOT NULL, `counter_account_id` TEXT, `counter_amount_cents` INTEGER, `category_id` TEXT, `currency` TEXT NOT NULL, `description` TEXT NOT NULL, `excluded_from_totals` INTEGER NOT NULL, `series_id` TEXT, `installment_number` INTEGER, `occurrence_month` TEXT, `auto_settle` INTEGER NOT NULL, `on_next_statement` INTEGER NOT NULL DEFAULT 0, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `deleted_at` INTEGER, `version` INTEGER NOT NULL, `pending_seq` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))",
    "CREATE INDEX IF NOT EXISTS `index_transactions_account_id_date` ON `transactions` (`account_id`, `date`)",
    "CREATE INDEX IF NOT EXISTS `index_transactions_counter_account_id_date` ON `transactions` (`counter_account_id`, `date`)",
    "CREATE INDEX IF NOT EXISTS `index_transactions_series_id` ON `transactions` (`series_id`)",
    "CREATE TABLE IF NOT EXISTS `transaction_series` (`id` TEXT NOT NULL, `kind` TEXT NOT NULL, `description` TEXT NOT NULL, `account_id` TEXT NOT NULL, `category_id` TEXT NOT NULL, `excluded_from_totals` INTEGER NOT NULL, `amount_cents` INTEGER NOT NULL, `currency` TEXT NOT NULL, `installments` INTEGER, `start_date` TEXT NOT NULL, `end_date` TEXT, `day_of_month` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `deleted_at` INTEGER, `version` INTEGER NOT NULL, `pending_seq` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))",
    "CREATE TABLE IF NOT EXISTS `sync_state` (`id` INTEGER NOT NULL, `cursor` TEXT, `last_success_at` INTEGER, `last_attempt_at` INTEGER, `last_error` TEXT, `schema_version` INTEGER NOT NULL, PRIMARY KEY(`id`))",
    "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
    "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'd8a83ed0b3bc2339e259794f9eb1de11')",
    "PRAGMA user_version = 7",
)

private const val SYNC_STATE =
    "INSERT INTO sync_state (id, cursor, last_success_at, last_attempt_at, last_error, schema_version) " +
        "VALUES (1, 'cursor-42', 100, 200, 'OFFLINE', 7)"

abstract class VersionSevenMigrationContract {

    abstract fun driver(): SQLiteDriver

    abstract fun fileFor(userId: String): String

    abstract suspend fun open(userId: String): DatabaseOpenResult

    abstract fun fileExists(userId: String): Boolean

    abstract fun deleteFiles(userIds: List<String>)

    /** Each row with the payment date it had in version 7. */
    private val rows: List<Pair<TransactionEntity, String?>> = listOf(
        row("tx-own-date", settled = true, version = 2) to "2026-03-10",
        row("tx-other-date", settled = true, pendingSeq = 5) to "2026-04-02",
        row("tx-pending", settled = false, pendingSeq = 6) to null,
        row("tx-deleted-paid", settled = true, deletedAt = 50, version = 4) to "2026-03-11",
        row("tx-on-statement", settled = false, installmentNumber = 1, version = 3) to null,
    )

    private val expected = rows.map { it.first }.sortedBy { it.id }

    private fun row(
        id: String,
        settled: Boolean,
        installmentNumber: Int? = null,
        deletedAt: Long? = null,
        version: Long = 0,
        pendingSeq: Long = 0,
    ) = TransactionEntity(
        id = id, type = "EXPENSE", amountCents = -900, date = "2026-03-10", settled = settled,
        accountId = "acc-card", counterAccountId = null, categoryId = "cat", currency = "BRL",
        description = "Item $id", excludedFromTotals = false,
        seriesId = installmentNumber?.let { "series" }, installmentNumber = installmentNumber,
        occurrenceMonth = null, autoSettle = true, createdAt = 40, updatedAt = 41, deletedAt = deletedAt,
        version = version, pendingSeq = pendingSeq,
    )

    private fun insert(entity: TransactionEntity, settledOn: String?): String {
        val columns = listOf(
            "id" to entity.id, "type" to entity.type, "amount_cents" to entity.amountCents, "date" to entity.date,
            "settled_on" to settledOn, "account_id" to entity.accountId, "category_id" to entity.categoryId,
            "currency" to entity.currency, "description" to entity.description,
            "excluded_from_totals" to 0, "series_id" to entity.seriesId,
            "installment_number" to entity.installmentNumber, "auto_settle" to 1, "on_next_statement" to 0,
            "created_at" to entity.createdAt, "updated_at" to entity.updatedAt, "deleted_at" to entity.deletedAt,
            "version" to entity.version, "pending_seq" to entity.pendingSeq,
        )
        val values = columns.joinToString { (_, value) ->
            when (value) {
                null -> "NULL"
                is Number -> value.toString()
                else -> "'$value'"
            }
        }
        return "INSERT INTO transactions (${columns.joinToString { it.first }}) VALUES ($values)"
    }

    private fun createVersionSeven(userId: String, extra: List<String>) {
        execute(userId, VERSION_7_SCHEMA + rows.map { insert(it.first, it.second) } + extra)
    }

    private fun execute(userId: String, statements: List<String>) {
        val connection = driver().open(fileFor(userId))
        try {
            statements.forEach { connection.execSQL(it) }
        } finally {
            connection.close()
        }
    }

    private fun scalar(connection: SQLiteConnection, sql: String): Long {
        val statement = connection.prepare(sql)
        try {
            assertTrue(statement.step())
            return statement.getLong(0)
        } finally {
            statement.close()
        }
    }

    private suspend fun onFile(userId: String, extra: List<String>, block: suspend (VelorDatabase) -> Unit) {
        deleteFiles(listOf(userId))
        try {
            createVersionSeven(userId, extra)
            val opened = open(userId)
            assertIs<DatabaseOpenResult.Opened>(opened)
            block(opened.database)
            opened.database.close()
        } finally {
            deleteFiles(listOf(userId))
        }
    }

    @Test
    fun paidRowsKeepTheMarkAndEveryOtherColumnStaysAsItWas() = runTest {
        onFile("migration-user-seven", listOf(SYNC_STATE)) { database ->
            assertEquals(expected, database.transactionDao().findAll().sortedBy { it.id })
            assertEquals(INDEXES_OF_VERSION_SIX, database.indexNames())
        }
    }

    @Test
    fun theCursorIsForgottenAndTheRestOfTheSyncStateStays() = runTest {
        onFile("migration-cursor-user-seven", listOf(SYNC_STATE)) { database ->
            assertEquals(
                SyncStateEntity(
                    cursor = null, lastSuccessAt = 100, lastAttemptAt = 200, lastError = "OFFLINE", schemaVersion = 7,
                ),
                database.syncStateDao().find(),
            )
        }
    }

    @Test
    fun aFileThatNeverSyncedMigratesToo() = runTest {
        onFile("migration-unsynced-user-seven", emptyList()) { database ->
            assertNull(database.syncStateDao().find())
            assertEquals(expected, database.transactionDao().findAll().sortedBy { it.id })
        }
    }

    @Test
    fun failedMigrationLeavesTheFileAndItsRowsUntouched() = runTest {
        val user = "migration-failure-user-seven"
        deleteFiles(listOf(user))
        try {
            // The last step of the migration fails, after the columns were already changed.
            createVersionSeven(
                user,
                listOf(
                    SYNC_STATE,
                    "CREATE TRIGGER reject_cursor BEFORE UPDATE ON sync_state BEGIN SELECT RAISE(ABORT, 'no'); END",
                ),
            )
            val first = open(user)
            assertTrue(first is DatabaseOpenResult.Failed, "a migration that cannot run must be reported as failed")
            assertTrue(fileExists(user), "the file must stay where it was")

            val check = driver().open(fileFor(user))
            try {
                assertEquals(7L, scalar(check, "PRAGMA user_version"))
                assertEquals(rows.size.toLong(), scalar(check, "SELECT COUNT(*) FROM transactions"))
                assertEquals(
                    rows.count { it.second != null }.toLong(),
                    scalar(check, "SELECT COUNT(*) FROM transactions WHERE settled_on IS NOT NULL"),
                )
                assertEquals(
                    0L,
                    scalar(check, "SELECT COUNT(*) FROM pragma_table_info('transactions') WHERE name = 'settled'"),
                    "the part of the migration that ran before the failure must be rolled back",
                )
                assertEquals(1L, scalar(check, "SELECT COUNT(*) FROM sync_state WHERE cursor = 'cursor-42'"))
                check.execSQL("DROP TRIGGER reject_cursor")
            } finally {
                check.close()
            }

            val opened = open(user)
            assertIs<DatabaseOpenResult.Opened>(opened)
            assertEquals(expected, opened.database.transactionDao().findAll().sortedBy { it.id })
            assertNull(opened.database.syncStateDao().find()?.cursor)
            opened.database.close()
        } finally {
            deleteFiles(listOf(user))
        }
    }
}
