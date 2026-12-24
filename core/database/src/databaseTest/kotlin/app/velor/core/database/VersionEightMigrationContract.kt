package app.velor.core.database

import androidx.sqlite.SQLiteDriver
import androidx.sqlite.execSQL
import app.velor.core.database.entity.TransactionSeriesEntity
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

private val VERSION_8_SCHEMA = listOf(
    "CREATE TABLE IF NOT EXISTS `accounts` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `sigla` TEXT NOT NULL, `kind` TEXT NOT NULL, `currency` TEXT NOT NULL, `opening_balance_cents` INTEGER NOT NULL, `opening_date` TEXT NOT NULL, `include_in_total` INTEGER NOT NULL, `settle_installments_from` TEXT, `institution_ispb` TEXT, `statement_closing_day` INTEGER, `archived_at` INTEGER, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `deleted_at` INTEGER, `version` INTEGER NOT NULL, `pending_seq` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))",
    "CREATE TABLE IF NOT EXISTS `categories` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `sigla` TEXT NOT NULL, `flow` TEXT NOT NULL, `system_key` TEXT, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `deleted_at` INTEGER, `version` INTEGER NOT NULL, `icon` TEXT, `pending_seq` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))",
    "CREATE TABLE IF NOT EXISTS `transactions` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `amount_cents` INTEGER NOT NULL, `date` TEXT NOT NULL, `settled` INTEGER NOT NULL DEFAULT 0, `account_id` TEXT NOT NULL, `counter_account_id` TEXT, `counter_amount_cents` INTEGER, `category_id` TEXT, `currency` TEXT NOT NULL, `description` TEXT NOT NULL, `excluded_from_totals` INTEGER NOT NULL, `series_id` TEXT, `installment_number` INTEGER, `occurrence_month` TEXT, `auto_settle` INTEGER NOT NULL, `on_next_statement` INTEGER NOT NULL DEFAULT 0, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `deleted_at` INTEGER, `version` INTEGER NOT NULL, `pending_seq` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))",
    "CREATE INDEX IF NOT EXISTS `index_transactions_account_id_date` ON `transactions` (`account_id`, `date`)",
    "CREATE INDEX IF NOT EXISTS `index_transactions_counter_account_id_date` ON `transactions` (`counter_account_id`, `date`)",
    "CREATE INDEX IF NOT EXISTS `index_transactions_series_id` ON `transactions` (`series_id`)",
    "CREATE TABLE IF NOT EXISTS `transaction_series` (`id` TEXT NOT NULL, `kind` TEXT NOT NULL, `description` TEXT NOT NULL, `account_id` TEXT NOT NULL, `category_id` TEXT NOT NULL, `excluded_from_totals` INTEGER NOT NULL, `amount_cents` INTEGER NOT NULL, `currency` TEXT NOT NULL, `installments` INTEGER, `start_date` TEXT NOT NULL, `end_date` TEXT, `day_of_month` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `deleted_at` INTEGER, `version` INTEGER NOT NULL, `pending_seq` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))",
    "CREATE TABLE IF NOT EXISTS `sync_state` (`id` INTEGER NOT NULL, `cursor` TEXT, `last_success_at` INTEGER, `last_attempt_at` INTEGER, `last_error` TEXT, `schema_version` INTEGER NOT NULL, PRIMARY KEY(`id`))",
    "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
    "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'c6ebcb7e6570f80b760ecc6fb0a104ea')",
    "PRAGMA user_version = 8",
)

private const val SERIES =
    "INSERT INTO transaction_series (id, kind, description, account_id, category_id, excluded_from_totals, " +
        "amount_cents, currency, installments, start_date, day_of_month, created_at, updated_at, version, " +
        "pending_seq) VALUES ('s1', 'INSTALLMENT', 'x', 'a', 'c', 0, -900, 'BRL', 2, '2026-03-10', 10, 40, 41, 3, 4)"

abstract class VersionEightMigrationContract {

    abstract fun driver(): SQLiteDriver

    abstract fun fileFor(userId: String): String

    abstract suspend fun open(userId: String): DatabaseOpenResult

    abstract fun deleteFiles(userIds: List<String>)

    @Test
    fun theNewColumnStartsOnAndTheRestOfTheSeriesStays() = runTest {
        val userId = "migration-user-eight"
        deleteFiles(listOf(userId))
        try {
            val connection = driver().open(fileFor(userId))
            try {
                (VERSION_8_SCHEMA + SERIES).forEach { connection.execSQL(it) }
            } finally {
                connection.close()
            }
            val opened = open(userId)
            assertIs<DatabaseOpenResult.Opened>(opened)
            assertEquals(
                listOf(
                    TransactionSeriesEntity(
                        id = "s1", kind = "INSTALLMENT", description = "x", accountId = "a", categoryId = "c",
                        excludedFromTotals = false, amountCents = -900, currency = "BRL", installments = 2,
                        startDate = "2026-03-10", endDate = null, dayOfMonth = 10, autoSettle = true,
                        createdAt = 40, updatedAt = 41, version = 3, pendingSeq = 4,
                    ),
                ),
                opened.database.transactionSeriesDao().findAll(),
            )
            opened.database.close()
        } finally {
            deleteFiles(listOf(userId))
        }
    }
}
