package app.velor.core.database

import app.velor.core.database.entity.AccountEntity
import app.velor.core.database.entity.CategoryEntity
import app.velor.core.database.entity.TransactionEntity
import app.velor.core.database.entity.TransactionSeriesEntity
import androidx.room3.useWriterConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

abstract class FinanceDatabaseContract {

    private val opened = mutableListOf<VelorDatabase>()

    abstract suspend fun open(userId: String): DatabaseOpenResult

    abstract suspend fun openUnreadable(): DatabaseOpenResult

    abstract fun fileExists(userId: String): Boolean

    abstract fun deleteFiles(userIds: List<String>)

    abstract fun preserve(userId: String, label: String)

    abstract fun preservedFileHasContent(userId: String, label: String): Boolean

    abstract fun deletePreserved(userId: String, label: String)

    private suspend fun VelorDatabase.upsertAccounts(vararg accounts: AccountEntity) {
        accounts.forEach { accountDao().upsert(it) }
    }

    private suspend fun database(userId: String): VelorDatabase {
        val result = open(userId)
        assertIs<DatabaseOpenResult.Opened>(result)
        return result.database.also { opened += it }
    }

    private fun finish(vararg userIds: String) {
        opened.forEach { it.close() }
        opened.clear()
        deleteFiles(userIds.toList())
    }

    @Test
    fun softDeletedRowsDisappearFromReadsAndFlows() = runTest {
        val user = "user-soft-delete"
        val db = database(user)
        db.upsertAccounts(account("a1"), account("a2"))
        db.transactionDao().upsert(expense("t1", "a1", "2026-06-10"))
        assertTrue(db.transactionDao().hasTransactions("a1"))

        val emptied = async(Dispatchers.Default) {
            withTimeout(WAIT_MS) { db.transactionDao().observeAll().first { it.isEmpty() } }
        }
        db.transactionDao().softDelete("t1", deletedAt = 5_000)
        emptied.await()
        db.accountDao().softDelete("a1", deletedAt = 5_000)

        assertNull(db.transactionDao().get("t1"))
        assertFalse(db.transactionDao().hasTransactions("a1"))
        assertEquals(listOf("a2"), db.accountDao().observeAll().first().map { it.id })
        assertNull(db.accountDao().get("a1"))
        assertEquals(5_000L, db.accountDao().find("a1")?.deletedAt)
        finish(user)
    }

    @Test
    fun insertMissingSkipsExistingIdsEvenDeletedOnes() = runTest {
        val user = "user-insert-missing"
        val db = database(user)
        db.transactionDao().upsert(expense("t1", "a1", "2026-06-10", description = "original"))
        db.transactionDao().softDelete("t1", deletedAt = 7_000)

        val inserted = db.transactionDao().insertMissing(
            listOf(expense("t1", "a1", "2026-06-10", description = "changed"), expense("t2", "a1", "2026-06-11")),
        )

        assertEquals(1, inserted)
        assertNull(db.transactionDao().get("t1"))
        assertEquals("original", db.transactionDao().find("t1")?.description)
        assertEquals(7_000L, db.transactionDao().find("t1")?.deletedAt)
        assertEquals(listOf("t2"), db.transactionDao().observeAll().first().map { it.id })

        db.categoryDao().upsert(category("c1"))
        db.categoryDao().softDelete("c1", deletedAt = 8_000)
        assertEquals(0, db.categoryDao().insertMissing(listOf(category("c1"))))
        assertNull(db.categoryDao().get("c1"))
        finish(user)
    }

    @Test
    fun accountQueryCoversBothTransferSides() = runTest {
        val user = "user-queries"
        val db = database(user)
        val dao = db.transactionDao()
        dao.upsertAll(
            listOf(
                transfer("tr", from = "a1", to = "a2", date = "2026-06-15"),
                expense("e1", "a1", "2026-05-31", settledOn = "2026-05-31"),
                expense("e2", "a3", "2026-06-20"),
                expense("e3", "a2", "2026-07-01", settledOn = "2026-07-01"),
            ),
        )

        assertEquals(listOf("e1", "tr"), dao.getByAccount("a1").map { it.id })
        assertEquals(listOf("tr", "e3"), dao.getByAccount("a2").map { it.id })
        finish(user)
    }

    @Test
    fun seriesChangeRollsBackEverythingWhenAnyPartFails() = runTest {
        val user = "user-rollback"
        val db = database(user)
        db.transactionDao().upsert(expense("old", "a1", "2026-06-01"))
        db.useWriterConnection { connection ->
            connection.usePrepared(
                "CREATE TRIGGER reject_boom BEFORE INSERT ON transactions WHEN NEW.id = 'boom' " +
                    "BEGIN SELECT RAISE(ABORT, 'boom'); END",
            ) { it.step() }
        }
        val failing = SeriesChange(
            series = series("s1"),
            upserts = listOf(expense("ok", "a1", "2026-06-02", seriesId = "s1"), expense("boom", "a1", "2026-06-03")),
            deletedTransactionIds = setOf("old"),
            at = 9_000,
        )

        val failed = runCatching { db.applySeriesChange(failing) }.isFailure

        assertTrue(failed)
        assertNull(db.transactionSeriesDao().find("s1"))
        assertNull(db.transactionDao().find("ok"))
        assertEquals(null, db.transactionDao().find("old")?.deletedAt)

        val good = SeriesChange(
            series = series("s1"),
            upserts = listOf(expense("ok", "a1", "2026-06-02", seriesId = "s1")),
            deletedTransactionIds = setOf("old"),
            at = 9_000,
        )
        db.applySeriesChange(good)
        assertEquals("s1", db.transactionSeriesDao().get("s1")?.id)
        assertEquals(listOf("ok"), db.transactionDao().getBySeries("s1").map { it.id })
        assertNull(db.transactionDao().get("old"))

        db.applySeriesChange(SeriesChange(series = series("s1"), deleteSeries = true, at = 9_500))
        assertNull(db.transactionSeriesDao().get("s1"))
        assertEquals(emptyList(), db.transactionSeriesDao().getMonthly())
        finish(user)
    }

    @Test
    fun restoringBringsBackDeletedRowsAndUndoesASeriesDeletion() = runTest {
        val user = "user-restore"
        val db = database(user)
        db.accountDao().upsert(account("a1").copy(institutionIspb = "60746948"))
        db.transactionSeriesDao().upsert(series("s1"))
        db.transactionDao().upsertAll(
            listOf(expense("t1", "a1", "2026-06-01", seriesId = "s1"), expense("t2", "a1", "2026-07-01", seriesId = "s1")),
        )
        db.applySeriesChange(
            SeriesChange(series = series("s1").copy(endDate = "2026-06-30"), deletedTransactionIds = setOf("t2"), at = 100),
        )
        assertNull(db.transactionDao().get("t2"))
        assertEquals("2026-06-30", db.transactionSeriesDao().get("s1")?.endDate)

        db.applySeriesChange(
            SeriesChange(series = series("s1"), restoreSeries = true, restoredTransactionIds = setOf("t2"), at = 200),
        )

        assertEquals(listOf("t1", "t2"), db.transactionDao().getBySeries("s1").map { it.id })
        assertNull(db.transactionSeriesDao().get("s1")?.endDate)
        db.applySeriesChange(SeriesChange(series = series("s1"), deleteSeries = true, at = 300))
        db.applySeriesChange(SeriesChange(series = series("s1"), restoreSeries = true, at = 400))
        assertEquals("s1", db.transactionSeriesDao().get("s1")?.id)
        db.accountDao().softDelete("a1", 500)
        db.accountDao().upsert(account("a1").copy(institutionIspb = "60746948"))
        assertNull(db.accountDao().get("a1"))
        db.accountDao().restore("a1", 600)
        assertEquals("60746948", db.accountDao().get("a1")?.institutionIspb)
        finish(user)
    }

    @Test
    fun completingMonthlySkipsDeletedSeriesAndCountsDeletedMonths() = runTest {
        val user = "user-complete-monthly"
        val db = database(user)
        db.accountDao().upsert(account("a1"))
        db.transactionSeriesDao().upsert(series("live"))
        db.transactionSeriesDao().upsert(series("gone"))
        db.transactionSeriesDao().softDelete("gone", 50)
        db.transactionDao().upsertAll(
            listOf(
                expense("live@2026-06", "a1", "2026-06-01", seriesId = "live").copy(occurrenceMonth = "2026-06"),
                expense("live@2026-07", "a1", "2026-07-01", seriesId = "live").copy(occurrenceMonth = "2026-07"),
            ),
        )
        db.transactionDao().softDelete("live@2026-07", 60)
        val seen = mutableMapOf<String, Set<String>>()

        val inserted = db.completeMonthlyOccurrences { series, months ->
            seen[series.id] = months
            listOf("2026-06", "2026-07", "2026-08").map { month ->
                expense("${series.id}@$month", "a1", "$month-01", seriesId = series.id).copy(occurrenceMonth = month)
            }
        }

        assertEquals(mapOf("live" to setOf("2026-06", "2026-07")), seen)
        assertEquals(1, inserted)
        assertEquals(listOf("live@2026-06", "live@2026-08"), db.transactionDao().getBySeries("live").map { it.id })
        assertTrue(db.transactionDao().getBySeries("gone").isEmpty())
        finish(user)
    }

    @Test
    fun installmentSettlementWritesAccountAndInstallmentsTogether() = runTest {
        val user = "user-settlement"
        val db = database(user)
        db.accountDao().upsert(account("a1"))
        db.transactionDao().upsert(expense("p1", "a1", "2026-06-01"))

        db.applyInstallmentSettlement(
            account("a1", name = "Renamed"),
            listOf(expense("p1", "a1", "2026-06-01", settledOn = "2026-06-01")),
        )

        assertEquals("Renamed", db.accountDao().get("a1")?.name)
        assertEquals("2026-06-01", db.transactionDao().get("p1")?.settledOn)
        finish(user)
    }

    @Test
    fun turningTheStatementOffIsSeenWholeByTheLedgerFlow() = runTest {
        val user = "user-ledger-settlement"
        val db = database(user)
        seedBeforeState(db)

        db.writesAreSeenWhole {
            applyInstallmentSettlement(
                account("a1", name = AFTER),
                listOf(
                    expense("p1", "a1", "2026-06-01", settledOn = "2026-06-01", description = AFTER),
                    expense("p2", "a1", "2026-07-01", settledOn = "2026-07-01", description = AFTER),
                ),
            )
        }
        finish(user)
    }

    @Test
    fun anImportIsSeenWholeByTheLedgerFlow() = runTest {
        val user = "user-ledger-import"
        val db = database(user)
        seedBeforeState(db)

        db.writesAreSeenWhole {
            importInTransaction { _ ->
                ImportChange(
                    accounts = listOf(RowChange(account("a1", name = AFTER), false)),
                    categories = emptyList(),
                    series = emptyList(),
                    transactions = listOf(
                        RowChange(expense("p1", "a1", "2026-06-01", description = AFTER), false),
                        RowChange(expense("p2", "a1", "2026-07-01", description = AFTER), false),
                    ),
                    at = 9_000,
                    result = Unit,
                )
            }
        }
        finish(user)
    }

    @Test
    fun theLedgerFlowLeavesOutDeletedRows() = runTest {
        val user = "user-ledger-deleted"
        val db = database(user)
        seedBeforeState(db)
        db.transactionDao().softDelete("p2", deletedAt = 5_000)

        val rows = withContext(Dispatchers.Default) { withTimeout(WAIT_MS) { db.observeLedgerRows().first() } }

        assertEquals(listOf("a1"), rows.accounts.map { it.id })
        assertEquals(listOf("p1"), rows.transactions.map { it.id })
        finish(user)
    }

    private suspend fun seedBeforeState(db: VelorDatabase) {
        db.accountDao().upsert(account("a1", name = BEFORE))
        db.transactionDao().upsertAll(
            listOf(
                expense("p1", "a1", "2026-06-01", description = BEFORE),
                expense("p2", "a1", "2026-07-01", description = BEFORE),
            ),
        )
    }

    private suspend fun VelorDatabase.writesAreSeenWhole(write: suspend VelorDatabase.() -> Unit) =
        withContext(Dispatchers.Default) {
            val emitted = Channel<LedgerRows>(Channel.UNLIMITED)
            val collecting = CoroutineScope(Dispatchers.Default).launch {
                observeLedgerRows().collect { emitted.send(it) }
            }
            try {
                withTimeout(WAIT_MS) {
                    assertEquals(setOf(BEFORE), emitted.receive().marks())
                    write()
                    val seen = mutableListOf<Set<String>>()
                    do {
                        val marks = emitted.receive().marks()
                        seen += marks
                    } while (marks != setOf(AFTER))
                    assertTrue(seen.all { it == setOf(BEFORE) || it == setOf(AFTER) }, "half-applied write seen: $seen")
                }
            } finally {
                collecting.cancel()
            }
        }

    private fun LedgerRows.marks() = (accounts.map { it.name } + transactions.map { it.description }).toSet()

    @Test
    fun snapshotReadsEveryRowIncludingDeletedOnes() = runTest {
        val user = "user-snapshot"
        val db = database(user)
        db.upsertAccounts(account("a1"), account("a2"))
        db.categoryDao().upsert(category("c1"))
        db.transactionSeriesDao().upsert(series("s1"))
        db.transactionDao().upsertAll(listOf(expense("t1", "a1", "2026-06-01"), expense("t2", "a1", "2026-06-02")))
        db.transactionDao().softDelete("t2", 5_000)
        db.accountDao().softDelete("a2", 5_000)

        val snapshot = db.readSnapshot()

        assertEquals(listOf("a1", "a2"), snapshot.accounts.map { it.id })
        assertEquals(5_000L, snapshot.accounts.first { it.id == "a2" }.deletedAt)
        assertEquals(listOf("t1", "t2"), snapshot.transactions.map { it.id })
        assertNull(snapshot.transactions.first { it.id == "t1" }.deletedAt)
        assertEquals(listOf("c1"), snapshot.categories.map { it.id })
        assertEquals(listOf("s1"), snapshot.series.map { it.id })
        finish(user)
    }

    @Test
    fun importWritesRestoresAndKeepsVersionInOneTransaction() = runTest {
        val user = "user-import"
        val db = database(user)
        db.accountDao().rawUpsert(account("a1").copy(version = 7))
        db.transactionDao().upsertAll(listOf(expense("t1", "a1", "2026-06-01"), expense("t2", "a1", "2026-06-02")))
        db.transactionDao().softDelete("t1", 5_000)

        val seen = db.importInTransaction { snapshot ->
            ImportChange(
                accounts = listOf(RowChange(account("a1", name = "Novo").copy(updatedAt = 42), false)),
                categories = listOf(RowChange(category("c9"), false)),
                series = emptyList(),
                transactions = listOf(
                    RowChange(expense("t1", "a1", "2026-06-01", description = "volta").copy(updatedAt = 43), true),
                    RowChange(expense("t3", "a1", "2026-06-03"), false),
                ),
                at = 9_000,
                result = snapshot.transactions.size,
            )
        }

        assertEquals(2, seen)
        val renamed = db.accountDao().get("a1")
        assertEquals("Novo", renamed?.name)
        assertEquals(7L, renamed?.version)
        val back = db.transactionDao().get("t1")
        assertEquals("volta", back?.description)
        assertEquals(43L, back?.updatedAt)
        assertNull(back?.deletedAt)
        assertEquals("c9", db.categoryDao().get("c9")?.id)
        assertEquals("t3", db.transactionDao().get("t3")?.id)
        assertEquals(1L, db.transactionDao().get("t2")?.updatedAt)
        finish(user)
    }

    @Test
    fun importRollsBackEverythingWhenAnyWriteFails() = runTest {
        val user = "user-import-rollback"
        val db = database(user)
        db.accountDao().upsert(account("a1"))
        db.transactionDao().upsert(expense("t1", "a1", "2026-06-01"))
        db.transactionDao().softDelete("t1", 5_000)
        db.useWriterConnection { connection ->
            connection.usePrepared(
                "CREATE TRIGGER reject_import_boom BEFORE INSERT ON transactions WHEN NEW.id = 'boom' " +
                    "BEGIN SELECT RAISE(ABORT, 'boom'); END",
            ) { it.step() }
        }

        val failed = runCatching {
            db.importInTransaction { _ ->
                ImportChange(
                    accounts = listOf(RowChange(account("a1", name = "Mudou"), false)),
                    categories = listOf(RowChange(category("c9"), false)),
                    series = emptyList(),
                    transactions = listOf(
                        RowChange(expense("t1", "a1", "2026-06-01"), true),
                        RowChange(expense("boom", "a1", "2026-06-03"), false),
                    ),
                    at = 9_000,
                    result = Unit,
                )
            }
        }.isFailure

        assertTrue(failed)
        assertEquals("Account a1", db.accountDao().get("a1")?.name)
        assertNull(db.categoryDao().find("c9"))
        assertNull(db.transactionDao().get("t1"))
        assertEquals(5_000L, db.transactionDao().find("t1")?.deletedAt)
        assertNull(db.transactionDao().find("boom"))
        finish(user)
    }

    @Test
    fun importWithNothingToWriteLeavesTheDatabaseAlone() = runTest {
        val user = "user-import-empty"
        val db = database(user)
        db.accountDao().upsert(account("a1"))

        val count = db.importInTransaction { snapshot ->
            ImportChange(emptyList(), emptyList(), emptyList(), emptyList(), at = 1, result = snapshot.accounts.size)
        }

        assertEquals(1, count)
        assertEquals(1L, db.accountDao().get("a1")?.updatedAt)
        finish(user)
    }

    @Test
    fun usersHaveSeparateFiles() = runTest {
        val first = "user-one@example.com"
        val second = "user-two@example.com"
        val firstDb = database(first)
        val secondDb = database(second)

        firstDb.accountDao().upsert(account("a1"))

        assertEquals(1, firstDb.accountDao().countAll())
        assertEquals(0, secondDb.accountDao().countAll())
        assertNotEquals(databaseFileName(first), databaseFileName(second))
        assertFalse(databaseFileName(first).contains("example"))
        assertTrue(fileExists(first) && fileExists(second))

        firstDb.close()
        opened.remove(firstDb)
        assertEquals(1, database(first).accountDao().countAll())
        finish(first, second)
    }

    @Test
    fun localUpsertKeepsVersionAndDeletedAt() = runTest {
        val user = "user-version"
        val db = database(user)
        db.transactionDao().rawUpsert(expense("t1", "a1", "2026-06-10").copy(version = 7, deletedAt = 3_000))
        db.accountDao().rawUpsert(account("a1").copy(version = 4))

        db.transactionDao().upsert(expense("t1", "a1", "2026-06-10", description = "edited"))
        db.accountDao().upsert(account("a1", name = "Edited"))

        val transaction = db.transactionDao().find("t1")
        assertEquals(7L, transaction?.version)
        assertEquals(3_000L, transaction?.deletedAt)
        assertEquals("edited", transaction?.description)
        assertEquals(4L, db.accountDao().find("a1")?.version)
        assertEquals("Edited", db.accountDao().get("a1")?.name)
        finish(user)
    }

    @Test
    fun destinationAmountIsStoredAndRecordLookupsSeeDeletedRows() = runTest {
        val user = "user-counter-amount"
        val db = database(user)
        db.upsertAccounts(account("a1"), account("a2").copy(currency = "USD"))
        val crossCurrency = transfer("t1", "a1", "a2", "2026-06-10").copy(counterAmountCents = 700)
        db.transactionDao().upsert(crossCurrency)
        db.transactionDao().upsert(expense("t2", "a1", "2026-06-11"))

        assertEquals(700L, db.transactionDao().find("t1")?.counterAmountCents)
        assertNull(db.transactionDao().find("t2")?.counterAmountCents)
        db.transactionDao().rawUpsert(crossCurrency.copy(counterAmountCents = 900))
        assertEquals(900L, db.transactionDao().find("t1")?.counterAmountCents)

        assertTrue(db.transactionDao().hasAnyRecord("a2"))
        db.transactionDao().softDelete("t1", 5_000)
        assertFalse(db.transactionDao().hasTransactions("a2"))
        assertTrue(db.transactionDao().hasAnyRecord("a2"))
        assertFalse(db.transactionDao().hasAnyRecord("a3"))

        db.transactionSeriesDao().upsert(series("s1").copy(accountId = "a3"))
        assertTrue(db.transactionSeriesDao().hasAnyOnAccount("a3"))
        db.transactionSeriesDao().softDelete("s1", 6_000)
        assertTrue(db.transactionSeriesDao().hasAnyOnAccount("a3"))
        assertFalse(db.transactionSeriesDao().hasAnyOnAccount("a4"))
        finish(user)
    }

    @Test
    fun preservingMovesTheFileAndStartsAnEmptyDatabase() = runTest {
        val user = "user-preserve"
        val db = database(user)
        db.accountDao().upsert(account("a1"))
        db.close()
        opened.clear()

        preserve(user, "t1")

        assertFalse(fileExists(user))
        assertTrue(preservedFileHasContent(user, "t1"))
        assertTrue(database(user).accountDao().observeAll().first().isEmpty())
        finish(user)
        deletePreserved(user, "t1")
    }

    @Test
    fun unreadableFileIsReportedAndKept() = runTest {
        val result = openUnreadable()
        assertIs<DatabaseOpenResult.Unreadable>(result)
    }

    private fun account(id: String, name: String = "Account $id") = AccountEntity(
        id = id, name = name, sigla = "AC", kind = "CHECKING", currency = "BRL", openingBalanceCents = 0,
        openingDate = "2026-01-01", includeInTotal = true, settleInstallmentsFrom = null, archivedAt = null,
        createdAt = 1, updatedAt = 1,
    )

    private fun category(id: String) = CategoryEntity(
        id = id, name = "Category $id", sigla = "CA", flow = "EXPENSE", systemKey = null, createdAt = 1, updatedAt = 1,
    )

    private fun series(id: String) = TransactionSeriesEntity(
        id = id, kind = "MONTHLY", description = "", accountId = "a1", categoryId = "c1",
        excludedFromTotals = false, amountCents = -1000, currency = "BRL", installments = null,
        startDate = "2026-06-01", endDate = null, dayOfMonth = 1, createdAt = 1, updatedAt = 1,
    )

    private fun expense(
        id: String,
        accountId: String,
        date: String,
        settledOn: String? = null,
        description: String = "",
        seriesId: String? = null,
    ) = TransactionEntity(
        id = id, type = "EXPENSE", amountCents = -1000, date = date, settledOn = settledOn, accountId = accountId,
        counterAccountId = null, categoryId = "c1", currency = "BRL", description = description,
        excludedFromTotals = false, seriesId = seriesId, installmentNumber = null, occurrenceMonth = null,
        autoSettle = true, createdAt = 1, updatedAt = 1,
    )

    private fun transfer(id: String, from: String, to: String, date: String) = TransactionEntity(
        id = id, type = "TRANSFER", amountCents = -2500, date = date, settledOn = null, accountId = from,
        counterAccountId = to, categoryId = null, currency = "BRL", description = "", excludedFromTotals = false,
        seriesId = null, installmentNumber = null, occurrenceMonth = null, autoSettle = true,
        createdAt = 1, updatedAt = 1,
    )

    private companion object {
        const val WAIT_MS = 10_000L
        const val BEFORE = "Before"
        const val AFTER = "After"
    }
}
