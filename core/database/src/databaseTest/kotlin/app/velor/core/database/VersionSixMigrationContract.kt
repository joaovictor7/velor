package app.velor.core.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.execSQL
import app.velor.core.database.entity.AccountEntity
import app.velor.core.database.entity.CategoryEntity
import app.velor.core.database.entity.TransactionEntity
import app.velor.core.database.entity.TransactionSeriesEntity
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val VERSION_6_SCHEMA = listOf(
    "CREATE TABLE IF NOT EXISTS `accounts` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `sigla` TEXT NOT NULL, `kind` TEXT NOT NULL, `currency` TEXT NOT NULL, `opening_balance_cents` INTEGER NOT NULL, `opening_date` TEXT NOT NULL, `include_in_total` INTEGER NOT NULL, `settle_installments_from` TEXT, `institution_ispb` TEXT, `statement_closing_day` INTEGER, `archived_at` INTEGER, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `deleted_at` INTEGER, `version` INTEGER NOT NULL, PRIMARY KEY(`id`))",
    "CREATE TABLE IF NOT EXISTS `categories` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `sigla` TEXT NOT NULL, `flow` TEXT NOT NULL, `system_key` TEXT, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `deleted_at` INTEGER, `version` INTEGER NOT NULL, `icon` TEXT, PRIMARY KEY(`id`))",
    "CREATE TABLE IF NOT EXISTS `transactions` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `amount_cents` INTEGER NOT NULL, `date` TEXT NOT NULL, `settled_on` TEXT, `account_id` TEXT NOT NULL, `counter_account_id` TEXT, `counter_amount_cents` INTEGER, `category_id` TEXT, `currency` TEXT NOT NULL, `description` TEXT NOT NULL, `excluded_from_totals` INTEGER NOT NULL, `series_id` TEXT, `installment_number` INTEGER, `occurrence_month` TEXT, `auto_settle` INTEGER NOT NULL, `on_next_statement` INTEGER NOT NULL DEFAULT 0, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `deleted_at` INTEGER, `version` INTEGER NOT NULL, PRIMARY KEY(`id`))",
    "CREATE INDEX IF NOT EXISTS `index_transactions_account_id_date` ON `transactions` (`account_id`, `date`)",
    "CREATE INDEX IF NOT EXISTS `index_transactions_counter_account_id_date` ON `transactions` (`counter_account_id`, `date`)",
    "CREATE INDEX IF NOT EXISTS `index_transactions_series_id` ON `transactions` (`series_id`)",
    "CREATE TABLE IF NOT EXISTS `transaction_series` (`id` TEXT NOT NULL, `kind` TEXT NOT NULL, `description` TEXT NOT NULL, `account_id` TEXT NOT NULL, `category_id` TEXT NOT NULL, `excluded_from_totals` INTEGER NOT NULL, `amount_cents` INTEGER NOT NULL, `currency` TEXT NOT NULL, `installments` INTEGER, `start_date` TEXT NOT NULL, `end_date` TEXT, `day_of_month` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `deleted_at` INTEGER, `version` INTEGER NOT NULL, PRIMARY KEY(`id`))",
    "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
    "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'f2657cee1e70bbdc36473088c5f4ead3')",
    "PRAGMA user_version = 6",
)

abstract class VersionSixMigrationContract {

    abstract fun driver(): SQLiteDriver

    abstract fun fileFor(userId: String): String

    abstract suspend fun open(userId: String): DatabaseOpenResult

    abstract fun fileExists(userId: String): Boolean

    abstract fun deleteFiles(userIds: List<String>)

    private val accounts = listOf(
        AccountEntity(
            id = "acc-checking", name = "Conta corrente", sigla = "CC", kind = "CHECKING", currency = "BRL",
            openingBalanceCents = 150_000, openingDate = "2026-01-01", includeInTotal = true,
            settleInstallmentsFrom = null, statementClosingDay = null, institutionIspb = "00360305", archivedAt = null, createdAt = 10,
            updatedAt = 20, version = 2,
        ),
        AccountEntity(
            id = "acc-card", name = "Cartao", sigla = "CT", kind = "CREDIT_CARD", currency = "BRL",
            openingBalanceCents = 0, openingDate = "2026-01-01", includeInTotal = false,
            settleInstallmentsFrom = "2026-02-01", statementClosingDay = 20, archivedAt = 99, createdAt = 11, updatedAt = 21,
        ),
    )

    private val categories = listOf(
        CategoryEntity(
            id = "category-groceries", name = "Supermercado", sigla = "SU", flow = "EXPENSE",
            systemKey = "groceries", createdAt = 1, updatedAt = 2, version = 1, icon = "groceries",
        ),
        CategoryEntity(
            id = "cat-own", name = "Pets e racao", sigla = "PE", flow = "EXPENSE", systemKey = null,
            createdAt = 3, updatedAt = 4, icon = "icon_from_a_future_version",
        ),
        CategoryEntity(
            id = "cat-deleted", name = "Antiga", sigla = "AN", flow = "INCOME", systemKey = null,
            createdAt = 5, updatedAt = 6, deletedAt = 7, version = 3,
        ),
    )

    private val series = listOf(
        TransactionSeriesEntity(
            id = "series-monthly", kind = "MONTHLY", description = "Aluguel", accountId = "acc-checking",
            categoryId = "cat-own", excludedFromTotals = false, amountCents = -120_000, currency = "BRL",
            installments = null, startDate = "2026-01-05", endDate = null, dayOfMonth = 5, createdAt = 30,
            updatedAt = 31,
        ),
        TransactionSeriesEntity(
            id = "series-installments", kind = "INSTALLMENTS", description = "Notebook", accountId = "acc-card",
            categoryId = "category-groceries", excludedFromTotals = false, amountCents = -300_000,
            currency = "BRL", installments = 3, startDate = "2026-02-10", endDate = "2026-04-10", dayOfMonth = 10,
            createdAt = 32, updatedAt = 33, deletedAt = null, version = 1,
        ),
    )

    private val transactions = listOf(
        transaction("tx-plain", date = "2026-03-01", categoryId = "category-groceries", amount = -5_000),
        transaction("tx-settled", date = "2026-03-02", settled = true, categoryId = "cat-own", amount = -900),
        transaction(
            "tx-deleted", date = "2026-03-04", categoryId = "cat-deleted", amount = 7_000, type = "INCOME",
            deletedAt = 50, version = 4,
        ),
        transaction(
            "tx-installment-1", date = "2026-02-10", categoryId = "category-groceries", amount = -100_000,
            accountId = "acc-card", seriesId = "series-installments", installmentNumber = 1,
        ),
        transaction(
            "tx-installment-2", date = "2026-03-10", categoryId = "category-groceries", amount = -100_000,
            accountId = "acc-card", seriesId = "series-installments", installmentNumber = 2, onNextStatement = true,
        ),
        transaction(
            "tx-monthly", date = "2026-03-05", categoryId = "cat-own", amount = -120_000,
            seriesId = "series-monthly", occurrenceMonth = "2026-03",
        ),
        transaction(
            "tx-transfer", date = "2026-03-06", categoryId = null, amount = -2_500, type = "TRANSFER",
            counterAccountId = "acc-card", counterAmountCents = 2_500,
        ),
    )

    private fun transaction(
        id: String,
        date: String,
        categoryId: String?,
        amount: Long,
        type: String = "EXPENSE",
        accountId: String = "acc-checking",
        counterAccountId: String? = null,
        counterAmountCents: Long? = null,
        settled: Boolean = false,
        seriesId: String? = null,
        installmentNumber: Int? = null,
        occurrenceMonth: String? = null,
        onNextStatement: Boolean = false,
        deletedAt: Long? = null,
        version: Long = 0,
    ) = TransactionEntity(
        id = id, type = type, amountCents = amount, date = date, settled = settled, accountId = accountId,
        counterAccountId = counterAccountId, counterAmountCents = counterAmountCents, categoryId = categoryId,
        currency = "BRL", description = "Item $id",
        excludedFromTotals = false, seriesId = seriesId, installmentNumber = installmentNumber,
        occurrenceMonth = occurrenceMonth, autoSettle = true, onNextStatement = onNextStatement, createdAt = 40, updatedAt = 41,
        deletedAt = deletedAt, version = version,
    )

    private fun createVersionSix(userId: String, extra: List<String> = emptyList()) {
        val connection = driver().open(fileFor(userId))
        try {
            (VERSION_6_SCHEMA + extra + rows()).forEach { connection.execSQL(it) }
        } finally {
            connection.close()
        }
    }

    private fun rows(): List<String> =
        accounts.map { insert("accounts", it.columns()) } +
            categories.map { insert("categories", it.columns()) } +
            series.map { insert("transaction_series", it.columns()) } +
            transactions.map { insert("transactions", it.columns()) }

    private fun insert(table: String, columns: List<Pair<String, Any?>>) =
        "INSERT INTO $table (${columns.joinToString { it.first }}) VALUES (${columns.joinToString { sql(it.second) }})"

    private fun sql(value: Any?): String = when (value) {
        null -> "NULL"
        is Boolean -> if (value) "1" else "0"
        is Number -> value.toString()
        else -> "'" + value.toString().replace("'", "''") + "'"
    }

    private fun AccountEntity.columns() = listOf(
        "id" to id, "name" to name, "sigla" to sigla, "kind" to kind, "currency" to currency,
        "opening_balance_cents" to openingBalanceCents, "opening_date" to openingDate,
        "include_in_total" to includeInTotal, "settle_installments_from" to settleInstallmentsFrom,
        "institution_ispb" to institutionIspb, "statement_closing_day" to statementClosingDay, "archived_at" to archivedAt, "created_at" to createdAt,
        "updated_at" to updatedAt, "deleted_at" to deletedAt, "version" to version,
    )

    private fun CategoryEntity.columns() = listOf(
        "id" to id, "name" to name, "sigla" to sigla, "flow" to flow, "system_key" to systemKey,
        "created_at" to createdAt, "updated_at" to updatedAt, "deleted_at" to deletedAt, "version" to version,
        "icon" to icon,
    )

    private fun TransactionSeriesEntity.columns() = listOf(
        "id" to id, "kind" to kind, "description" to description, "account_id" to accountId,
        "category_id" to categoryId, "excluded_from_totals" to excludedFromTotals, "amount_cents" to amountCents,
        "currency" to currency, "installments" to installments, "start_date" to startDate, "end_date" to endDate,
        "day_of_month" to dayOfMonth, "created_at" to createdAt, "updated_at" to updatedAt,
        "deleted_at" to deletedAt, "version" to version,
    )

    private fun TransactionEntity.columns() = listOf(
        "id" to id, "type" to type, "amount_cents" to amountCents, "date" to date, "settled_on" to OLD_PAYMENT_DATE.takeIf { settled },
        "account_id" to accountId, "counter_account_id" to counterAccountId,
        "counter_amount_cents" to counterAmountCents, "category_id" to categoryId,
        "currency" to currency, "description" to description, "excluded_from_totals" to excludedFromTotals,
        "series_id" to seriesId, "installment_number" to installmentNumber, "occurrence_month" to occurrenceMonth,
        "auto_settle" to autoSettle, "on_next_statement" to onNextStatement, "created_at" to createdAt,
        "updated_at" to updatedAt, "deleted_at" to deletedAt, "version" to version,
    )

    private fun pendingAfterMigration(version: Long) = if (version == 0L) 1L else 0L

    private suspend fun assertEverythingStored(database: VelorDatabase) {
        assertEquals(
            accounts.map { it.copy(pendingSeq = pendingAfterMigration(it.version)) }.sortedBy { it.id },
            database.accountDao().findAll().sortedBy { it.id },
        )
        assertEquals(
            categories.map { it.copy(pendingSeq = pendingAfterMigration(it.version)) }.sortedBy { it.id },
            database.categoryDao().findAll().sortedBy { it.id },
        )
        assertEquals(
            series.map { it.copy(pendingSeq = pendingAfterMigration(it.version)) }.sortedBy { it.id },
            database.transactionSeriesDao().findAll().sortedBy { it.id },
        )
        assertEquals(
            transactions.map { it.copy(pendingSeq = pendingAfterMigration(it.version)) }.sortedBy { it.id },
            database.transactionDao().findAll().sortedBy { it.id },
        )
        assertNull(database.syncStateDao().find())
    }

    @Test
    fun realVersionSixFileOpensInTheCurrentVersionWithEverythingEqualAndNeverSentRowsPending() = runTest {
        val user = "migration-user-six"
        deleteFiles(listOf(user))
        try {
            createVersionSix(user)
            val opened = open(user)
            assertIs<DatabaseOpenResult.Opened>(opened)
            val database = opened.database
            assertEverythingStored(database)
            assertEquals(INDEXES_OF_VERSION_SIX, database.indexNames())
            assertEquals(
                transactions.count { it.version == 0L },
                database.readPending(limit = 1_000).transactions.size,
            )
            database.close()

            val reopened = open(user)
            assertIs<DatabaseOpenResult.Opened>(reopened)
            assertEverythingStored(reopened.database)
            reopened.database.close()
        } finally {
            deleteFiles(listOf(user))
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

    @Test
    fun failedMigrationLeavesTheFileAndItsRowsUntouched() = runTest {
        val user = "migration-failure-user-six"
        deleteFiles(listOf(user))
        try {
            createVersionSix(user)
            val connection = driver().open(fileFor(user))
            try {
                connection.execSQL("ALTER TABLE transactions ADD COLUMN pending_seq INTEGER NOT NULL DEFAULT 0")
            } finally {
                connection.close()
            }
            val first = open(user)
            assertTrue(first is DatabaseOpenResult.Failed, "a migration that cannot run must be reported as failed")
            assertTrue(fileExists(user), "the file must stay where it was")

            val check = driver().open(fileFor(user))
            try {
                assertEquals(6L, scalar(check, "PRAGMA user_version"))
                assertEquals(transactions.size.toLong(), scalar(check, "SELECT COUNT(*) FROM transactions"))
                assertEquals(accounts.size.toLong(), scalar(check, "SELECT COUNT(*) FROM accounts"))
                assertEquals(
                    0L,
                    scalar(check, "SELECT COUNT(*) FROM pragma_table_info('accounts') WHERE name = 'pending_seq'"),
                    "the part of the migration that ran before the failure must be rolled back",
                )
                assertEquals(
                    0L,
                    scalar(check, "SELECT COUNT(*) FROM sqlite_master WHERE name = 'sync_state'"),
                )
                check.execSQL("ALTER TABLE transactions DROP COLUMN pending_seq")
            } finally {
                check.close()
            }

            val opened = open(user)
            assertIs<DatabaseOpenResult.Opened>(opened)
            assertEverythingStored(opened.database)
            assertEquals(INDEXES_OF_VERSION_SIX, opened.database.indexNames())
            opened.database.close()
        } finally {
            deleteFiles(listOf(user))
        }
    }
}
