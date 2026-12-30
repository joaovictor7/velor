package app.velor.core.database

import app.velor.core.database.entity.AccountEntity
import app.velor.core.database.entity.AlertEntity
import app.velor.core.database.entity.CategoryEntity
import app.velor.core.database.entity.SyncStateEntity
import app.velor.core.database.entity.TransactionEntity
import app.velor.core.database.entity.TransactionSeriesEntity
import androidx.room3.useReaderConnection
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
    fun aNewFileHasOnlyTheIndexesOfThePortQueries() = runTest {
        val user = "user-indexes"
        val names = database(user).useReaderConnection { connection ->
            val sql = "SELECT name FROM sqlite_master WHERE type = 'index' AND name LIKE 'index_%'"
            connection.usePrepared(sql) { statement ->
                buildSet { while (statement.step()) add(statement.getText(0)) }
            }
        }

        assertEquals(
            setOf(
                "index_transactions_account_id_date",
                "index_transactions_counter_account_id_date",
                "index_transactions_series_id",
            ),
            names,
        )
        finish(user)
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
                expense("e1", "a1", "2026-05-31", settled = true),
                expense("e2", "a3", "2026-06-20"),
                expense("e3", "a2", "2026-07-01", settled = true),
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
            listOf(expense("p1", "a1", "2026-06-01", settled = true)),
        )

        assertEquals("Renamed", db.accountDao().get("a1")?.name)
        assertEquals("2026-06-01", db.transactionDao().get("p1")?.date)
        assertEquals(true, db.transactionDao().get("p1")?.settled)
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
                    expense("p1", "a1", "2026-06-01", settled = true, description = AFTER),
                    expense("p2", "a1", "2026-07-01", settled = true, description = AFTER),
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

    private suspend fun VelorDatabase.pendingIds(): Set<String> = readPending(limit = 1_000).let { pending ->
        (pending.categories.map { it.id } + pending.accounts.map { it.id } + pending.series.map { it.id } +
            pending.transactions.map { it.id }).toSet()
    }

    private suspend fun VelorDatabase.sendEverything(version: Long = 10): Int {
        val pending = readPending(limit = 1_000)
        return confirmSent(
            SentRows(
                accounts = pending.accounts.map { SentRow(it.id, it.pendingSeq, version) },
                categories = pending.categories.map { SentRow(it.id, it.pendingSeq, version) },
                series = pending.series.map { SentRow(it.id, it.pendingSeq, version) },
                transactions = pending.transactions.map { SentRow(it.id, it.pendingSeq, version) },
            ),
        )
    }

    @Test
    fun upsertSoftDeleteRestoreAndInsertMissingMarkTheRowPending() = runTest {
        val user = "user-pending-single"
        val db = database(user)
        db.categoryDao().upsert(category("c1"))
        db.accountDao().upsert(account("a1"))
        db.transactionSeriesDao().upsert(series("s1"))
        db.transactionDao().upsert(expense("t1", "a1", "2026-06-10"))
        assertEquals(setOf("c1", "a1", "s1", "t1"), db.pendingIds())
        assertEquals(1, db.accountDao().observePendingCount().first())
        assertEquals(4, db.sendEverything())
        assertEquals(emptySet(), db.pendingIds())
        assertEquals(0, db.accountDao().observePendingCount().first())

        db.transactionDao().softDelete("t1", deletedAt = 5_000)
        assertEquals(setOf("t1"), db.pendingIds())
        assertTrue(db.readPending(10).transactions.single().deletedAt == 5_000L)
        db.sendEverything()
        db.transactionDao().restore("t1", restoredAt = 6_000)
        assertEquals(setOf("t1"), db.pendingIds())
        db.sendEverything()

        db.accountDao().upsert(account("a1", name = "Renamed"))
        assertEquals(setOf("a1"), db.pendingIds())
        assertEquals(10L, db.accountDao().find("a1")?.version)
        db.sendEverything()

        db.categoryDao().softDelete("c1", deletedAt = 7_000)
        db.transactionSeriesDao().softDelete("s1", deletedAt = 7_000)
        db.accountDao().softDelete("a1", deletedAt = 7_000)
        db.categoryDao().restore("c1", restoredAt = 8_000)
        db.transactionSeriesDao().restore("s1", restoredAt = 8_000)
        db.accountDao().restore("a1", restoredAt = 8_000)
        assertEquals(setOf("c1", "s1", "a1"), db.pendingIds())
        assertEquals(2L, db.accountDao().find("a1")?.pendingSeq)
        db.sendEverything()

        assertEquals(1, db.categoryDao().insertMissing(listOf(category("c1"), category("c2"))))
        val missing = listOf(expense("t1", "a1", "2026-06-10"), expense("t9", "a1", "2026-06-11"))
        assertEquals(1, db.transactionDao().insertMissing(missing))
        assertEquals(setOf("c2", "t9"), db.pendingIds())
        finish(user)
    }

    @Test
    fun atomicWritesAndImportMarkEveryRowTheyTouch() = runTest {
        val user = "user-pending-atomic"
        val db = database(user)
        val installment = expense("t1", "a1", "2026-06-10", seriesId = "s1")
        db.applySeriesChange(SeriesChange(series("s1"), upserts = listOf(installment), at = 1_000))
        assertEquals(setOf("s1", "t1"), db.pendingIds())
        db.sendEverything()

        db.applySeriesChange(
            SeriesChange(
                series("s1"), deleteSeries = true, deletedTransactionIds = setOf("t1"), at = 2_000,
            ),
        )
        assertEquals(setOf("s1", "t1"), db.pendingIds())
        db.sendEverything()
        db.applySeriesChange(
            SeriesChange(
                series("s1"), restoreSeries = true, restoredTransactionIds = setOf("t1"), at = 3_000,
            ),
        )
        assertEquals(setOf("s1", "t1"), db.pendingIds())
        db.sendEverything()

        val settled = expense("t1", "a1", "2026-06-10", settled = true)
        db.applyInstallmentSettlement(account("a1"), listOf(settled))
        assertEquals(setOf("a1", "t1"), db.pendingIds())
        db.sendEverything()

        db.completeMonthlyOccurrences { _, _ -> listOf(expense("occurrence-1", "a1", "2026-07-01", seriesId = "s1")) }
        assertEquals(setOf("occurrence-1"), db.pendingIds())
        db.sendEverything()

        db.importInTransaction { _ ->
            ImportChange(
                accounts = listOf(RowChange(account("a2"), restore = false)),
                categories = listOf(RowChange(category("c5"), restore = false)),
                series = emptyList(),
                transactions = listOf(
                    RowChange(expense("t1", "a1", "2026-06-10"), restore = false, deletedAt = 4_000),
                ),
                at = 4_000,
                result = Unit,
            )
        }
        assertEquals(setOf("a2", "c5", "t1"), db.pendingIds())
        finish(user)
    }

    @Test
    fun serverWritesKeepTheRowAsReceivedWithoutMarkingItPending() = runTest {
        val user = "user-server-write"
        val db = database(user)
        db.accountDao().upsert(account("a-local"))
        db.accountDao().upsert(account("a-conflict"))
        assertEquals(setOf("a-local", "a-conflict"), db.pendingIds())

        val result = db.applyServerChange(RowIds(accounts = setOf("a-conflict", "a-new"))) { snapshot ->
            assertEquals(setOf("a-conflict"), snapshot.accounts.map { it.id }.toSet())
            ServerChange(
                accounts = listOf(
                    account("a-new").copy(version = 7),
                    account("a-gone").copy(version = 8, deletedAt = 9_000),
                    account("a-conflict", name = "From the server").copy(version = 9, updatedAt = 3),
                ),
                categories = listOf(category("c-new").copy(version = 11)),
                series = listOf(series("s-new").copy(version = 12)),
                transactions = listOf(expense("t-new", "a-new", "2026-06-10").copy(version = 13)),
                cursor = "cursor-1",
                result = "applied",
            )
        }

        assertEquals("applied", result)
        assertEquals(setOf("a-local"), db.pendingIds())
        assertEquals(7L, db.accountDao().find("a-new")?.version)
        assertEquals(0L, db.accountDao().find("a-new")?.pendingSeq)
        assertEquals(9_000L, db.accountDao().find("a-gone")?.deletedAt)
        assertEquals(8L, db.accountDao().find("a-gone")?.version)
        assertEquals("From the server", db.accountDao().find("a-conflict")?.name)
        assertEquals(9L, db.accountDao().find("a-conflict")?.version)
        assertEquals(11L, db.categoryDao().find("c-new")?.version)
        assertEquals(12L, db.transactionSeriesDao().find("s-new")?.version)
        assertEquals(13L, db.transactionDao().find("t-new")?.version)
        assertEquals("cursor-1", db.syncStateDao().find()?.cursor)

        db.applyServerChange(RowIds()) { ServerChange(result = Unit) }
        assertEquals("cursor-1", db.syncStateDao().find()?.cursor)
        db.applyServerChange(RowIds()) { ServerChange(cursor = "cursor-2", result = Unit) }
        assertEquals("cursor-2", db.syncStateDao().find()?.cursor)
        finish(user)
    }

    @Test
    fun serverBatchThatFailsKeepsNeitherRowsNorCursor() = runTest {
        val user = "user-server-rollback"
        val db = database(user)
        db.applyServerChange(RowIds()) { ServerChange(cursor = "before", result = Unit) }
        db.useWriterConnection { connection ->
            connection.usePrepared(
                "CREATE TRIGGER reject_server_boom BEFORE INSERT ON transactions WHEN NEW.id = 'boom' " +
                    "BEGIN SELECT RAISE(ABORT, 'boom'); END",
            ) { it.step() }
        }

        val failed = runCatching {
            db.applyServerChange(RowIds()) { _ ->
                ServerChange(
                    accounts = listOf(account("a-new").copy(version = 3)),
                    transactions = listOf(expense("boom", "a-new", "2026-06-10")),
                    cursor = "after",
                    result = Unit,
                )
            }
        }.isFailure

        assertTrue(failed)
        assertNull(db.accountDao().find("a-new"))
        assertEquals("before", db.syncStateDao().find()?.cursor)
        finish(user)
    }

    @Test
    fun confirmationDoesNotClearARowThatChangedAfterItWasRead() = runTest {
        val user = "user-confirm-changed"
        val db = database(user)
        db.accountDao().upsert(account("a1"))
        db.transactionDao().upsert(expense("t1", "a1", "2026-06-10"))
        val read = db.readPending(10)
        val accountSeen = read.accounts.single().pendingSeq
        val transactionSeen = read.transactions.single().pendingSeq

        db.accountDao().upsert(account("a1", name = "Changed meanwhile"))
        db.transactionDao().softDelete("t1", deletedAt = 5_000)

        val cleared = db.confirmSent(
            SentRows(
                accounts = listOf(SentRow("a1", accountSeen, version = 5)),
                transactions = listOf(SentRow("t1", transactionSeen, version = 6)),
            ),
        )

        assertEquals(0, cleared)
        assertEquals(setOf("a1", "t1"), db.pendingIds())
        assertEquals(5L, db.accountDao().find("a1")?.version)
        assertEquals(6L, db.transactionDao().find("t1")?.version)

        val again = db.readPending(10)
        val second = db.confirmSent(
            SentRows(
                accounts = again.accounts.map { SentRow(it.id, it.pendingSeq, version = 8) },
                transactions = again.transactions.map { SentRow(it.id, it.pendingSeq, version = 3) },
            ),
        )
        assertEquals(2, second)
        assertEquals(emptySet(), db.pendingIds())
        assertEquals(8L, db.accountDao().find("a1")?.version)
        assertEquals(6L, db.transactionDao().find("t1")?.version)
        finish(user)
    }

    @Test
    fun pendingRowsComeInDependencyOrderWithinTheLimit() = runTest {
        val user = "user-pending-order"
        val db = database(user)
        db.transactionDao().upsert(expense("t2", "a1", "2026-06-11"))
        db.transactionDao().upsert(expense("t1", "a1", "2026-06-10"))
        db.transactionSeriesDao().upsert(series("s1"))
        db.accountDao().upsert(account("a2"))
        db.accountDao().upsert(account("a1"))
        db.categoryDao().upsert(category("c1"))
        db.transactionDao().softDelete("t2", deletedAt = 5_000)

        fun PendingRows.ids() = categories.map { it.id } + accounts.map { it.id } + series.map { it.id } +
            transactions.map { it.id }

        assertEquals(emptyList(), db.readPending(0).ids())
        assertEquals(listOf("c1"), db.readPending(1).ids())
        assertEquals(listOf("c1", "a1", "a2"), db.readPending(3).ids())
        assertEquals(listOf("c1", "a1", "a2", "s1"), db.readPending(4).ids())
        assertEquals(listOf("c1", "a1", "a2", "s1", "t1"), db.readPending(5).ids())
        assertEquals(listOf("c1", "a1", "a2", "s1", "t1", "t2"), db.readPending(500).ids())
        assertEquals(5_000L, db.readPending(500).transactions.single { it.id == "t2" }.deletedAt)
        assertEquals(6, db.readPending(500).size)

        db.confirmSent(SentRows(accounts = listOf(SentRow("a1", seen = 1, version = 4))))
        assertEquals(listOf("c1", "a2", "s1", "t1", "t2"), db.readPending(500).ids())
        finish(user)
    }

    @Test
    fun syncStateStartsEmptyAndKeepsTheLastSuccessWhenAnAttemptFails() = runTest {
        val user = "user-sync-state"
        val db = database(user)
        assertNull(db.syncStateDao().find())

        db.syncStateDao().recordFailure(at = 1_000, code = "NETWORK")
        assertEquals(
            SyncStateEntity(lastAttemptAt = 1_000, lastError = "NETWORK"),
            db.syncStateDao().find(),
        )
        db.syncStateDao().recordSuccess(at = 2_000)
        db.syncStateDao().recordFailure(at = 3_000, code = "SERVER")
        val failed = db.syncStateDao().find()
        assertEquals(2_000L, failed?.lastSuccessAt)
        assertEquals(3_000L, failed?.lastAttemptAt)
        assertEquals("SERVER", failed?.lastError)

        db.applyServerChange(RowIds()) { ServerChange(cursor = "cursor-9", result = Unit) }
        db.syncStateDao().recordSuccess(at = 4_000)
        val ok = db.syncStateDao().find()
        assertEquals("cursor-9", ok?.cursor)
        assertEquals(4_000L, ok?.lastSuccessAt)
        assertNull(ok?.lastError)
        assertEquals(ok, db.syncStateDao().observe().first())
        finish(user)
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
        settled: Boolean = false,
        description: String = "",
        seriesId: String? = null,
    ) = TransactionEntity(
        id = id, type = "EXPENSE", amountCents = -1000, date = date, settled = settled, accountId = accountId,
        counterAccountId = null, categoryId = "c1", currency = "BRL", description = description,
        excludedFromTotals = false, seriesId = seriesId, installmentNumber = null, occurrenceMonth = null,
        autoSettle = true, createdAt = 1, updatedAt = 1,
    )

    private fun transfer(id: String, from: String, to: String, date: String) = TransactionEntity(
        id = id, type = "TRANSFER", amountCents = -2500, date = date, accountId = from,
        counterAccountId = to, categoryId = null, currency = "BRL", description = "", excludedFromTotals = false,
        seriesId = null, installmentNumber = null, occurrenceMonth = null, autoSettle = true,
        createdAt = 1, updatedAt = 1,
    )

    @Test
    fun replanningReplacesOnlyTheUpcomingAlertsAndKeepsThePassedOnesAndTheirReading() = runTest {
        val user = "user-alerts-replan"
        val dao = database(user).alertDao()
        dao.replaceUpcoming(
            listOf(alert("passed", 1_000), alert("kept", 5_000), alert("dropped", 6_000)),
            now = 0,
            discardBefore = 0,
        )
        dao.markAllRead(1_000)

        val upcoming = dao.replaceUpcoming(listOf(alert("kept", 5_000), alert("new", 7_000)), 2_000, 0)

        assertEquals(listOf("kept", "new"), upcoming.map { it.id })
        assertEquals(
            listOf("passed" to true, "kept" to false, "new" to false),
            dao.observeAll().first().map { it.id to it.read },
        )
        finish(user)
    }

    @Test
    fun replanningWithoutAnyPlannedAlertNeitherRemovesNorUnreadsThePassedOnes() = runTest {
        val user = "user-alerts-empty-plan"
        val dao = database(user).alertDao()
        dao.replaceUpcoming(listOf(alert("passed", 1_000), alert("future", 5_000)), now = 0, discardBefore = 0)
        dao.markAllRead(1_000)

        val upcoming = dao.replaceUpcoming(emptyList(), now = 2_000, discardBefore = 0)

        assertEquals(emptyList(), upcoming)
        assertEquals(listOf("passed" to true), dao.observeAll().first().map { it.id to it.read })
        finish(user)
    }

    @Test
    fun aPlannedAlertAlreadyDeliveredIsNeitherRecreatedNorUnread() = runTest {
        val user = "user-alerts-delivered"
        val dao = database(user).alertDao()
        dao.replaceUpcoming(listOf(alert("a", 1_000)), now = 0, discardBefore = 0)
        dao.markAllRead(1_000)

        dao.replaceUpcoming(listOf(alert("a", 1_000)), now = 2_000, discardBefore = 0)
        val upcoming = dao.replaceUpcoming(listOf(alert("a", 9_000)), now = 2_000, discardBefore = 0)

        assertEquals(emptyList(), upcoming)
        assertEquals(listOf(alert("a", 1_000).copy(read = true)), dao.observeAll().first())
        finish(user)
    }

    @Test
    fun anAlertStillAheadKeepsTheOldInstantWhenItsNewTimeAlreadyPassed() = runTest {
        val user = "user-alerts-earlier-hour"
        val dao = database(user).alertDao()
        dao.replaceUpcoming(listOf(alert("today", 9_000)), now = 1_000, discardBefore = 0)

        val upcoming = dao.replaceUpcoming(listOf(alert("today", 2_000)), now = 3_000, discardBefore = 0)

        assertEquals(listOf(alert("today", 9_000)), upcoming)
        finish(user)
    }

    @Test
    fun anAlertNeverPlannedWhoseTimeAlreadyPassedIsNotCreated() = runTest {
        val user = "user-alerts-retroactive"
        val dao = database(user).alertDao()

        dao.replaceUpcoming(listOf(alert("past", 1_000), alert("now", 2_000)), now = 2_000, discardBefore = 0)

        assertEquals(emptyList(), dao.observeAll().first())
        finish(user)
    }

    @Test
    fun alertsOlderThanTheCutAreDiscarded() = runTest {
        val user = "user-alerts-cut"
        val dao = database(user).alertDao()
        dao.replaceUpcoming(listOf(alert("old", 999), alert("edge", 1_000)), now = 0, discardBefore = 0)

        dao.replaceUpcoming(listOf(alert("old", 999), alert("edge", 1_000)), now = 5_000, discardBefore = 1_000)

        assertEquals(listOf("edge"), dao.observeAll().first().map { it.id })
        finish(user)
    }

    @Test
    fun markingAllReadStopsAtTheGivenInstantAndMarkingAGroupAtItsTypeAndDay() = runTest {
        val user = "user-alerts-read"
        val dao = database(user).alertDao()
        dao.replaceUpcoming(
            listOf(
                alert("a", 1_000),
                alert("b", 2_000),
                alert("c", 3_000, type = "EXPECTED_INCOME"),
                alert("d", 3_000, day = "2026-06-11"),
                alert("e", 3_000),
            ),
            now = 0,
            discardBefore = 0,
        )
        suspend fun read() = dao.observeAll().first().filter { it.read }.map { it.id }.toSet()

        dao.markAllRead(1_000)
        assertEquals(setOf("a"), read())

        dao.markGroupRead("OVERDUE_PAYMENT", "2026-06-10")
        assertEquals(setOf("a", "b", "e"), read())
        finish(user)
    }

    private fun alert(id: String, notifyAt: Long, type: String = "OVERDUE_PAYMENT", day: String = "2026-06-10") =
        AlertEntity(id = id, type = type, targetId = "target-$id", day = day, notifyAt = notifyAt)

    private companion object {
        const val WAIT_MS = 10_000L
        const val BEFORE = "Before"
        const val AFTER = "After"
    }

    @Test
    fun yearlySeriesAreCompletedAndFetchedWithTheMonthlyOnes() = runTest {
        val user = "user-yearly"
        val db = database(user)
        db.accountDao().upsert(account("a1"))
        db.categoryDao().upsert(category("c1"))
        db.transactionSeriesDao().upsert(series("yearly").copy(kind = "YEARLY"))
        db.transactionSeriesDao().upsert(series("monthly").copy(createdAt = 2))
        db.transactionSeriesDao().upsert(series("parts").copy(kind = "INSTALLMENT", installments = 2))
        db.transactionDao().upsertAll(
            listOf(expense("yearly@2026-06", "a1", "2026-06-01", seriesId = "yearly").copy(occurrenceMonth = "2026-06")),
        )
        val seen = mutableMapOf<String, Set<String>>()

        db.completeMonthlyOccurrences { series, months ->
            seen[series.id] = months
            emptyList()
        }

        assertEquals(listOf("yearly", "monthly"), db.transactionSeriesDao().getMonthly().map { it.id })
        assertEquals(mapOf("yearly" to setOf("2026-06"), "monthly" to emptySet()), seen)
        finish(user)
    }
}
