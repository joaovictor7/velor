package app.velor.core.testing.finance

import app.velor.core.domain.finance.exchange.ImportDecision
import app.velor.core.domain.finance.exchange.ImportRow
import app.velor.core.domain.finance.exchange.ImportWrites
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.repository.LedgerReading
import app.velor.core.domain.finance.rule.InstallmentSettlementChange
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.sync.CursorAdvance
import app.velor.core.domain.finance.sync.PendingBatch
import app.velor.core.domain.finance.sync.SentRow
import app.velor.core.domain.finance.sync.SentRows
import app.velor.core.domain.finance.sync.ServerDecision
import app.velor.core.domain.finance.sync.ServerRecord
import app.velor.core.domain.finance.sync.ServerWrites
import app.velor.core.domain.finance.sync.SyncIds
import app.velor.core.domain.finance.sync.SyncRecord
import app.velor.core.domain.finance.sync.SyncSnapshot
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

abstract class FinanceStorageContract {

    /** A new implementation that follows the user of [auth]; [FinanceDevice.close] releases what it holds. */
    protected abstract fun device(auth: AuthRepository): FinanceDevice

    private class Signed(val auth: FakeStorageAuthRepository, val device: FinanceDevice, val userId: String)

    private var users = 0

    private fun newUserId() = "contract-${Clock.System.now().toEpochMilliseconds()}-${users++}"

    private fun contract(block: suspend CoroutineScope.(Signed) -> Unit) = runTest(timeout = 2.minutes) {
        withContext(Dispatchers.Default) {
            val userId = newUserId()
            val auth = FakeStorageAuthRepository(userId)
            val device = device(auth)
            try {
                withTimeout(WAIT_MS) { device.storage.state.first { it == FinanceStorageState.Ready } }
                block(Signed(auth, device, userId))
            } finally {
                device.close()
            }
        }
    }

    private suspend fun Signed.switchUser() {
        val before = device.storage.generation.value
        auth.use(newUserId())
        withTimeout(WAIT_MS) {
            device.storage.generation.first { it > before }
            device.storage.state.first { it == FinanceStorageState.Ready }
        }
    }

    @Test
    fun localWritesMarkTheRowPendingAndKeepTheServerVersion() = contract { signed ->
        val device = signed.device
        device.categories.upsert(category("c1"))
        device.accounts.upsert(account("a1"))
        device.series.apply(SeriesWrite(series("s1"), at = at(10)))
        device.transactions.upsert(expense("t1"))
        assertEquals(setOf("c1", "a1", "s1", "t1"), device.pending().ids().toSet())
        assertEquals(4, device.sendEverything(version = 10))
        assertTrue(device.pending().ids().isEmpty())
        device.accounts.upsert(account("a1", name = "Renamed"))
        val renamed = device.pending().accounts.single()
        assertEquals(10L, renamed.version)
        assertEquals(1L, renamed.pendingChange)
        device.accounts.upsert(account("a1", name = "Again"))
        assertEquals(2L, device.pending().accounts.single().pendingChange)
        assertEquals("Again", device.accounts.get("a1")?.name)
    }

    @Test
    fun softDeletedRowsDisappearFromReadsAndFlowsAndStayInTheSnapshot() = contract { signed ->
        val device = signed.device
        device.accounts.upsert(account("a1"))
        device.accounts.upsert(account("a2"))
        device.categories.upsert(category("c1"))
        device.transactions.upsert(expense("t1"))
        device.sendEverything()
        device.transactions.delete("t1", at(5_000))
        device.accounts.delete("a1", at(5_000))
        device.categories.delete("c1", at(5_000))
        assertNull(device.transactions.get("t1"))
        assertNull(device.accounts.get("a1"))
        assertNull(device.categories.get("c1"))
        assertFalse(device.transactions.hasTransactions("a1"))
        assertTrue(device.accounts.hasRecords("a1"))
        assertEquals(listOf("a2"), device.accounts.observeAll().first().map { it.id })
        assertTrue(device.transactions.observeAll().first().isEmpty())
        assertTrue(device.categories.observeAll().first().isEmpty())
        val snapshot = device.data.readSnapshot()
        assertEquals(listOf("a1", "a2"), snapshot.accounts.map { it.value.id })
        assertEquals(at(5_000), snapshot.accounts.first().deletedAt)
        assertEquals(at(5_000), snapshot.accounts.first().value.updatedAt)
        assertEquals(at(5_000), snapshot.transactions.single().deletedAt)
        assertEquals(at(5_000), snapshot.categories.single().deletedAt)
        assertEquals(setOf("t1", "a1", "c1"), device.pending().ids().toSet())
    }

    @Test
    fun onlyLiveAccountsAndTransactionsCountAsRecords() = contract { signed ->
        val device = signed.device
        assertFalse(device.store.hasRecords())
        device.categories.upsert(category("c1"))
        assertFalse(device.store.hasRecords())
        device.accounts.upsert(account("a1"))
        assertTrue(device.store.hasRecords())
        device.accounts.delete("a1", at(5_000))
        assertFalse(device.store.hasRecords())
        device.transactions.upsert(expense("t1"))
        assertTrue(device.store.hasRecords())
        device.transactions.delete("t1", at(5_000))
        assertFalse(device.store.hasRecords())
    }

    @Test
    fun deleteAndRestoreActOnlyOnTheStateThatAllowsThem() = contract { signed ->
        val device = signed.device
        device.accounts.upsert(account("a1"))
        device.sendEverything()
        device.accounts.restore("a1", at(100))
        device.accounts.delete("missing", at(100))
        assertTrue(device.pending().ids().isEmpty())
        device.accounts.delete("a1", at(200))
        device.accounts.delete("a1", at(300))
        assertEquals(1L, device.pending().accounts.single().pendingChange)
        assertEquals(at(200), device.pending().accounts.single().deletedAt)
        device.accounts.upsert(account("a1", name = "Edited"))
        assertNull(device.accounts.get("a1"))
        device.accounts.restore("a1", at(400))
        assertEquals("Edited", device.accounts.get("a1")?.name)
        assertEquals(at(400), device.accounts.get("a1")?.updatedAt)
        assertEquals(3L, device.pending().accounts.single().pendingChange)
    }

    @Test
    fun timesAreStoredWithMillisecondPrecision() = contract { signed ->
        val device = signed.device
        val precise = Instant.fromEpochSeconds(1, 2_345_678)
        device.accounts.upsert(account("a1").copy(createdAt = precise, updatedAt = precise))
        assertEquals(at(1_002), device.accounts.get("a1")?.createdAt)
        assertEquals(at(1_002), device.accounts.get("a1")?.updatedAt)
        device.accounts.delete("a1", precise)
        assertEquals(at(1_002), device.pending().accounts.single().deletedAt)
    }

    @Test
    fun insertMissingSkipsExistingIdsEvenDeletedOnes() = contract { signed ->
        val device = signed.device
        device.categories.upsert(category("c1"))
        device.categories.delete("c1", at(8_000))
        device.sendEverything()
        device.categories.insertMissing(listOf(category("c1"), category("c2")))
        assertNull(device.categories.get("c1"))
        assertEquals(listOf("c2"), device.categories.observeAll().first().map { it.id })
        assertEquals(listOf("c2"), device.pending().ids())
    }

    @Test
    fun readsComeInTheOrderOfTheirQueries() = contract { signed ->
        val device = signed.device
        device.accounts.upsert(account("b", created = 2))
        device.accounts.upsert(account("c", created = 1))
        device.accounts.upsert(account("a", created = 2))
        device.transactions.upsert(expense("t3", date = "2026-07-01", created = 1))
        device.transactions.upsert(expense("t2", date = "2026-06-01", created = 5))
        device.transactions.upsert(expense("t1", date = "2026-06-01", created = 9))
        assertEquals(listOf("c", "a", "b"), device.accounts.observeAll().first().map { it.id })
        assertEquals(listOf("t2", "t1", "t3"), device.transactions.observeAll().first().map { it.id })
        assertEquals(listOf("t3", "t2", "t1"), device.data.readSnapshot().transactions.map { it.value.id })
        assertEquals(listOf("t3", "t2", "t1"), device.pending().transactions.map { it.value.id })
    }

    @Test
    fun transactionQueriesCoverBothTransferSidesAndTheLastUsedAccount() = contract { signed ->
        val device = signed.device
        device.transactions.upsert(transfer("tr", from = "a1", to = "a2", date = "2026-06-15", created = 4))
        device.transactions.upsert(expense("e1", "a1", "2026-05-31", created = 1))
        device.transactions.upsert(expense("e2", "a3", "2026-06-20", created = 2))
        device.transactions.upsert(expense("e3", "a2", "2026-07-01", created = 3))
        device.transactions.upsert(expense("s", "a1", "2026-07-02", created = 8, seriesId = "s1"))
        device.transactions.upsert(expense("adj", "a1", created = 9).copy(type = TransactionType.ADJUSTMENT))
        assertEquals(listOf("e1", "adj", "tr", "s"), device.transactions.getByAccount("a1").map { it.id })
        assertEquals(listOf("tr", "e3"), device.transactions.getByAccount("a2").map { it.id })
        assertEquals("a1", device.transactions.lastUsedAccountId(setOf("a1", "a2", "a3")))
        assertEquals("a2", device.transactions.lastUsedAccountId(setOf("a2", "a3")))
        assertNull(device.transactions.lastUsedAccountId(emptySet()))
        assertEquals(listOf("s"), device.transactions.getBySeries("s1").map { it.id })
        assertEquals(5, device.transactions.countByCategory("c1"))
        assertTrue(device.transactions.hasTransactions("a2"))
    }

    @Test
    fun recordLookupsSeeDeletedRows() = contract { signed ->
        val device = signed.device
        device.transactions.upsert(transfer("t1", from = "a1", to = "a2"))
        device.transactions.delete("t1", at(5_000))
        assertFalse(device.transactions.hasTransactions("a2"))
        assertTrue(device.accounts.hasRecords("a2"))
        assertFalse(device.accounts.hasRecords("a3"))
        device.series.apply(SeriesWrite(series("s1").copy(accountId = "a3"), at = at(1)))
        device.series.apply(SeriesWrite(series("s1"), deleteSeries = true, at = at(2)))
        assertTrue(device.accounts.hasRecords("a3"))
    }

    @Test
    fun aSeriesWriteDeletesAndRestoresTheSeriesWithItsTransactions() = contract { signed ->
        val device = signed.device
        val first = expense("t1", date = "2026-06-01", seriesId = "s1")
        val second = expense("t2", date = "2026-07-01", seriesId = "s1")
        device.series.apply(SeriesWrite(series("s1"), upserts = listOf(first, second), at = at(1)))
        assertEquals(setOf("s1", "t1", "t2"), device.pending().ids().toSet())
        device.sendEverything()
        device.series.apply(
            SeriesWrite(series("s1"), deleteSeries = true, deletedTransactionIds = setOf("t2"), at = at(100)),
        )
        assertNull(device.series.get("s1"))
        assertTrue(device.series.observeAll().first().isEmpty())
        assertEquals(listOf("t1"), device.transactions.getBySeries("s1").map { it.id })
        assertEquals(setOf("s1", "t2"), device.pending().ids().toSet())
        device.series.apply(
            SeriesWrite(series("s1"), restoreSeries = true, restoredTransactionIds = setOf("t2"), at = at(200)),
        )
        assertEquals("s1", device.series.get("s1")?.id)
        assertEquals(listOf("t1", "t2"), device.transactions.getBySeries("s1").map { it.id })
    }

    @Test
    fun completingRecurringSeriesSkipsDeletedOnesAndCountsDeletedMonths() = contract { signed ->
        val device = signed.device
        val june = YearMonth(2026, 6)
        val july = YearMonth(2026, 7)
        val august = YearMonth(2026, 8)
        device.series.apply(SeriesWrite(series("live", created = 1), at = at(1)))
        device.series.apply(SeriesWrite(series("yearly", created = 2).copy(kind = SeriesKind.YEARLY), at = at(1)))
        val parts = series("parts", created = 3).copy(kind = SeriesKind.INSTALLMENT, installments = 2)
        device.series.apply(SeriesWrite(parts, at = at(1)))
        device.series.apply(SeriesWrite(series("gone"), at = at(1)))
        device.series.apply(SeriesWrite(series("gone"), deleteSeries = true, at = at(2)))
        device.transactions.upsert(occurrence("live", june))
        device.transactions.upsert(occurrence("live", july))
        device.transactions.delete("live@$july", at(60))
        val seen = mutableListOf<Pair<String, Set<YearMonth>>>()
        device.series.completeMonthly { series, months ->
            seen += series.id to months.toSet()
            if (series.id == "live") listOf(june, july, august).map { occurrence(series.id, it) } else emptyList()
        }
        assertEquals(listOf("live" to setOf(june, july), "yearly" to emptySet()), seen)
        assertEquals(listOf("live@$june", "live@$august"), device.transactions.getBySeries("live").map { it.id })
        assertEquals(1L, device.pending().transactions.first { it.value.id == "live@$august" }.pendingChange)
    }

    @Test
    fun aCompletionThatFailsInsertsNothing() = contract { signed ->
        val device = signed.device
        device.series.apply(SeriesWrite(series("s1", created = 1), at = at(1)))
        device.series.apply(SeriesWrite(series("s2", created = 2), at = at(1)))
        val failed = runCatching {
            device.series.completeMonthly { series, _ ->
                check(series.id == "s1")
                listOf(occurrence(series.id, YearMonth(2026, 6)))
            }
        }.isFailure
        assertTrue(failed)
        assertTrue(device.transactions.observeAll().first().isEmpty())
    }

    @Test
    fun installmentSettlementIsSeenWholeByTheLedger() = contract { signed ->
        val device = signed.device
        device.seedBeforeState()
        writesAreSeenWhole(device) {
            device.accounts.applyInstallmentSettlement(
                InstallmentSettlementChange(
                    account("a1", name = AFTER),
                    listOf(
                        expense("p1", description = AFTER).copy(settled = true),
                        expense("p2", description = AFTER).copy(settled = true),
                    ),
                ),
            )
        }
        assertTrue(device.transactions.get("p1")?.settled == true)
    }

    @Test
    fun anImportIsSeenWholeByTheLedger() = contract { signed ->
        val device = signed.device
        device.seedBeforeState()
        val owner = device.store.owner()
        writesAreSeenWhole(device) {
            device.data.importData(owner) {
                ImportDecision(
                    ImportWrites(
                        accounts = listOf(ImportRow(account("a1", name = AFTER), restore = false)),
                        transactions = listOf(
                            ImportRow(expense("p1", description = AFTER), restore = false),
                            ImportRow(expense("p2", description = AFTER), restore = false),
                        ),
                        at = at(9_000),
                    ),
                    Unit,
                )
            }
        }
    }

    @Test
    fun theLedgerLeavesOutDeletedRowsAndTellsTheUnsentOnes() = contract { signed ->
        val device = signed.device
        device.seedBeforeState()
        device.sendEverything()
        device.transactions.delete("p2", at(5_000))
        device.transactions.upsert(expense("p3"))
        val reading = withTimeout(WAIT_MS) { device.ledger.observe().first() }
        assertEquals(listOf("a1"), reading.accounts.map { it.id })
        assertEquals(listOf("p1", "p3"), reading.transactions.map { it.id })
        assertEquals(setOf("p3"), reading.unsentTransactionIds)
        assertTrue(reading.unsentAccountIds.isEmpty())
    }

    @Test
    fun importWritesRestoresAndKeepsTheVersion() = contract { signed ->
        val device = signed.device
        device.serverWrites(ServerWrites(accounts = listOf(ServerRecord(account("a1"), null, 7))))
        device.transactions.upsert(expense("t1"))
        device.transactions.upsert(expense("t2"))
        device.transactions.delete("t1", at(5_000))
        device.sendEverything()
        val seen = device.data.importData(device.store.owner()) { snapshot ->
            ImportDecision(
                ImportWrites(
                    accounts = listOf(ImportRow(account("a1", name = "New"), restore = false)),
                    categories = listOf(ImportRow(category("c9"), restore = false)),
                    transactions = listOf(
                        ImportRow(expense("t1", description = "back"), restore = true),
                        ImportRow(expense("t3"), restore = false, deletedAt = at(4_000)),
                    ),
                    at = at(9_000),
                ),
                snapshot.transactions.size,
            )
        }
        assertEquals(2, seen)
        assertEquals("New", device.accounts.get("a1")?.name)
        assertEquals(7L, device.pending().accounts.single().version)
        assertEquals("back", device.transactions.get("t1")?.description)
        assertEquals("c9", device.categories.get("c9")?.id)
        assertNull(device.transactions.get("t3"))
        assertEquals(setOf("a1", "c9", "t1", "t3"), device.pending().ids().toSet())
    }

    @Test
    fun anImportThatFailsOrWritesNothingLeavesTheDataAlone() = contract { signed ->
        val device = signed.device
        device.accounts.upsert(account("a1"))
        device.sendEverything()
        val owner = device.store.owner()
        val failed = runCatching {
            device.data.importData<Unit>(owner) { error("refused") }
        }.isFailure
        assertTrue(failed)
        val count = device.data.importData(owner) { snapshot ->
            ImportDecision(ImportWrites(at = at(1)), snapshot.accounts.size)
        }
        assertEquals(1, count)
        assertTrue(device.pending().ids().isEmpty())
    }

    @Test
    fun tagsAreStoredDeletedAndRestoredWithoutRewritingTheLinks() = contract { signed ->
        val device = signed.device
        device.tags.upsert(tag("g1"))
        device.tags.upsert(tag("g2"))
        device.transactions.upsert(expense("t1").copy(tagIds = listOf("g2", "g1")))
        device.transactions.upsert(expense("t2").copy(tagIds = listOf("g1")))
        device.series.apply(SeriesWrite(series("s1").copy(tagIds = listOf("g1")), at = at(1)))
        assertEquals(listOf("g2", "g1"), device.transactions.get("t1")?.tagIds)
        assertEquals(listOf("g1"), device.series.get("s1")?.tagIds)
        assertEquals(2, device.transactions.countByTag("g1"))
        assertEquals(0, device.transactions.countByTag("g"))
        device.sendEverything()
        device.transactions.delete("t2", at(5_000))
        assertEquals(1, device.transactions.countByTag("g1"))
        device.sendEverything()

        device.tags.delete("g1", at(6_000))

        assertNull(device.tags.get("g1"))
        assertEquals(listOf("g2"), device.tags.observeAll().first().map { it.id })
        assertEquals(listOf("g2", "g1"), device.transactions.get("t1")?.tagIds)
        assertEquals(listOf("g1"), device.pending().ids())
        assertEquals(at(6_000), device.data.readSnapshot().tags.single { it.value.id == "g1" }.deletedAt)

        device.tags.restore("g1", at(7_000))

        assertEquals("Tag g1", device.tags.get("g1")?.name)
        assertEquals(listOf("g1"), device.pending().ids())
    }

    @Test
    fun pendingTagsAreCountedSkippedAndConfirmed() = contract { signed ->
        val device = signed.device
        device.tags.upsert(tag("g1"))
        device.categories.upsert(category("c1"))
        device.accounts.upsert(account("a1"))
        assertEquals(listOf("c1", "g1", "a1"), device.pending().ids())
        assertEquals(listOf("c1", "a1"), device.store.readPending(10, setOf("g1")).ids())
        withTimeout(WAIT_MS) {
            device.store.observePendingCount().first { it == 3 }
            assertEquals(setOf("g1"), device.store.observePendingIds().first { it.tags.isNotEmpty() }.tags)
        }
        device.sendEverything(version = 4)
        assertTrue(device.pending().ids().isEmpty())
        device.tags.upsert(tag("g1", name = "Renamed"))
        assertEquals(4L, device.pending().tags.single().version)
    }

    @Test
    fun tagsFromTheServerAreStoredWithoutMarkingThemPending() = contract { signed ->
        val device = signed.device
        device.serverWrites(
            ServerWrites(
                tags = listOf(ServerRecord(tag("g1"), null, 3), ServerRecord(tag("g2"), at(9), 4)),
                transactions = listOf(ServerRecord(expense("t1").copy(tagIds = listOf("g1")), null, 5)),
                cursor = "c",
            ),
        )
        assertTrue(device.pending().ids().isEmpty())
        assertEquals(listOf("g1"), device.tags.observeAll().first().map { it.id })
        assertEquals(listOf("g1"), device.transactions.get("t1")?.tagIds)
        val stored = device.stored(SyncIds(tags = setOf("g1", "g2")))
        assertEquals(setOf("g1", "g2"), stored.tags.map { it.value.id }.toSet())
    }

    @Test
    fun importWritesAndRestoresTags() = contract { signed ->
        val device = signed.device
        device.tags.upsert(tag("g1"))
        device.tags.delete("g1", at(5))
        val owner = device.data.readSnapshot().owner
        val writes = ImportWrites(
            tags = listOf(
                ImportRow(tag("g1", name = "Back"), restore = true),
                ImportRow(tag("g2"), restore = false),
            ),
            at = at(10),
        )

        device.data.importData(owner) { ImportDecision(writes, Unit) }

        assertEquals(setOf("Back", "Tag g2"), device.tags.observeAll().first().map { it.name }.toSet())
    }

    @Test
    fun pendingRowsComeInDependencyOrderWithinTheLimit() = contract { signed ->
        val device = signed.device
        device.transactions.upsert(expense("t2", created = 2))
        device.transactions.upsert(expense("t1", created = 1))
        device.series.apply(SeriesWrite(series("s1"), at = at(1)))
        device.accounts.upsert(account("a2"))
        device.accounts.upsert(account("a1"))
        device.categories.upsert(category("c1"))
        device.transactions.delete("t2", at(5_000))
        suspend fun ids(limit: Int, skip: Set<String> = emptySet()) = device.store.readPending(limit, skip).ids()
        assertEquals(emptyList(), ids(0))
        assertEquals(listOf("c1"), ids(1))
        assertEquals(listOf("c1", "a1", "a2"), ids(3))
        assertEquals(listOf("c1", "a1", "a2", "s1"), ids(4))
        assertEquals(listOf("c1", "a1", "a2", "s1", "t1", "t2"), ids(500))
        assertEquals(listOf("a1", "a2", "s1"), ids(3, skip = setOf("c1")))
        assertEquals(at(5_000), device.pending().transactions.single { it.value.id == "t2" }.deletedAt)
        device.store.confirmSent(device.store.owner(), SentRows(accounts = listOf(SentRow("a1", 1, 4))))
        assertEquals(listOf("c1", "a2", "s1", "t1", "t2"), ids(500))
    }

    @Test
    fun pendingCountIdsAndStampFollowWritesAndConfirmations() = contract { signed ->
        val device = signed.device
        assertEquals(0, withTimeout(WAIT_MS) { device.store.observePendingCount().first() })
        assertEquals(0L, withTimeout(WAIT_MS) { device.store.observePendingStamp().first() })
        device.categories.upsert(category("c1"))
        device.accounts.upsert(account("a1"))
        device.accounts.upsert(account("a1", name = "Edited"))
        withTimeout(WAIT_MS) {
            assertEquals(2, device.store.observePendingCount().first { it == 2 })
            assertEquals(3L, device.store.observePendingStamp().first { it == 3L })
            val ids = device.store.observePendingIds().first()
            assertEquals(setOf("c1"), ids.categories)
            assertEquals(setOf("a1"), ids.accounts)
        }
        device.sendEverything()
        withTimeout(WAIT_MS) {
            device.store.observePendingCount().first { it == 0 }
            device.store.observePendingStamp().first { it == 0L }
        }
    }

    @Test
    fun serverBatchIsStoredAsReceivedWithoutMarkingItPending() = contract { signed ->
        val device = signed.device
        device.accounts.upsert(account("a-local"))
        device.accounts.upsert(account("a-conflict"))
        val result = device.store.applyFromServer(
            device.store.owner(),
            SyncIds(accounts = setOf("a-conflict", "a-new")),
        ) { snapshot ->
            assertEquals(listOf("a-conflict"), snapshot.accounts.map { it.value.id })
            val accounts = listOf(
                ServerRecord(account("a-new"), null, 7),
                ServerRecord(account("a-gone"), at(9_000), 8),
                ServerRecord(account("a-conflict", name = "From the server"), null, 9),
            )
            ServerDecision(
                ServerWrites(
                    categories = listOf(ServerRecord(category("c-new"), null, 11)),
                    accounts = accounts,
                    series = listOf(ServerRecord(series("s-new"), null, 12)),
                    transactions = listOf(ServerRecord(expense("t-new"), null, 13)),
                    cursor = "cursor-1",
                ),
                "applied",
            )
        }
        assertEquals("applied", result)
        assertEquals(listOf("a-local"), device.pending().ids())
        val stored = device.stored(
            SyncIds(
                categories = setOf("c-new"),
                accounts = setOf("a-new", "a-gone", "a-conflict"),
                series = setOf("s-new"),
                transactions = setOf("t-new"),
            ),
        )
        assertEquals(
            mapOf("a-new" to 7L, "a-gone" to 8L, "a-conflict" to 9L),
            stored.accounts.associate { it.value.id to it.version },
        )
        assertEquals(at(9_000), stored.accounts.single { it.value.id == "a-gone" }.deletedAt)
        assertEquals("From the server", device.accounts.get("a-conflict")?.name)
        assertEquals(11L, stored.categories.single().version)
        assertEquals(12L, stored.series.single().version)
        assertEquals(13L, stored.transactions.single().version)
        assertEquals("cursor-1", device.store.readState().cursor)
        assertEquals("cursor-1", device.store.observeState().first().cursor)
        device.serverWrites(ServerWrites())
        assertEquals("cursor-1", device.store.readState().cursor)
    }

    @Test
    fun aServerDeletionOverAPendingRowIsStoredAndTheMarkDropped() = contract { signed ->
        val device = signed.device
        device.accounts.upsert(account("a1"))
        device.serverWrites(ServerWrites(accounts = listOf(ServerRecord(account("a1"), at(8), 40))))
        val stored = device.stored(SyncIds(accounts = setOf("a1"))).accounts.single()
        assertEquals(at(8), stored.deletedAt)
        assertEquals(40L, stored.version)
        assertFalse(stored.isPending)
    }

    @Test
    fun aServerBatchThatFailsKeepsNeitherRowsNorCursor() = contract { signed ->
        val device = signed.device
        device.serverWrites(ServerWrites(cursor = "before"))
        val failed = runCatching {
            device.store.applyFromServer<Unit>(device.store.owner(), SyncIds()) { error("refused") }
        }.isFailure
        assertTrue(failed)
        assertEquals("before", device.store.readState().cursor)
    }

    @Test
    fun aLargeServerPageIsWrittenWhole() = contract { signed ->
        val device = signed.device
        val page = (1..PAGE).map { ServerRecord(expense("t$it", created = it.toLong()), null, it.toLong()) }
        device.serverWrites(ServerWrites(transactions = page, cursor = "page-1"))
        assertEquals(PAGE, device.transactions.observeAll().first().size)
        assertEquals("page-1", device.store.readState().cursor)
    }

    @Test
    fun theCursorOfAPushIsSavedOnlyOverTheOneThatWasSent() = contract { signed ->
        val device = signed.device
        val owner = device.store.owner()
        device.serverWrites(ServerWrites(cursor = "cursor-1"))
        device.store.confirmSent(owner, SentRows(), CursorAdvance("cursor-0", "cursor-9"))
        assertEquals("cursor-1", device.store.readState().cursor)
        device.store.confirmSent(owner, SentRows(), CursorAdvance("cursor-1", "cursor-2"))
        assertEquals("cursor-2", device.store.readState().cursor)
    }

    @Test
    fun confirmationDoesNotClearARowThatChangedAfterItWasRead() = contract { signed ->
        val device = signed.device
        device.accounts.upsert(account("a1"))
        device.transactions.upsert(expense("t1"))
        val read = device.pending()
        device.accounts.upsert(account("a1", name = "Changed meanwhile"))
        device.transactions.delete("t1", at(5_000))
        val owner = device.store.owner()
        val cleared = device.store.confirmSent(
            owner,
            SentRows(
                accounts = listOf(SentRow("a1", read.accounts.single().pendingChange, 5)),
                transactions = listOf(SentRow("t1", read.transactions.single().pendingChange, 6)),
            ),
        )
        assertEquals(0, cleared)
        val again = device.pending()
        assertEquals(5L, again.accounts.single().version)
        assertEquals(6L, again.transactions.single().version)
        val second = device.store.confirmSent(
            owner,
            SentRows(
                accounts = again.accounts.map { SentRow(it.value.id, it.pendingChange, 8) },
                transactions = again.transactions.map { SentRow(it.value.id, it.pendingChange, 3) },
            ),
        )
        assertEquals(2, second)
        val stored = device.stored(SyncIds(accounts = setOf("a1"), transactions = setOf("t1")))
        assertEquals(8L, stored.accounts.single().version)
        assertEquals(6L, stored.transactions.single().version)
    }

    @Test
    fun anIgnoredDeletionIsAppliedOnlyToARowThatDidNotChange() = contract { signed ->
        val device = signed.device
        listOf("1", "2").forEach {
            device.categories.upsert(category("c$it"))
            device.accounts.upsert(account("a$it"))
            device.series.apply(SeriesWrite(series("s$it"), at = at(1)))
            device.transactions.upsert(expense("t$it"))
        }
        val read = device.pending()
        device.categories.upsert(category("c2").copy(name = "Edited"))
        device.accounts.upsert(account("a2", name = "Edited"))
        device.series.apply(SeriesWrite(series("s2").copy(description = "Edited"), at = at(2)))
        device.transactions.upsert(expense("t2", description = "Edited"))
        fun sent(id: String, seen: Long) = SentRow(id, seen, 40, deletedAt = at(9_000))
        val cleared = device.store.confirmSent(
            device.store.owner(),
            SentRows(
                categories = read.categories.map { sent(it.value.id, it.pendingChange) },
                accounts = read.accounts.map { sent(it.value.id, it.pendingChange) },
                series = read.series.map { sent(it.value.id, it.pendingChange) },
                transactions = read.transactions.map { sent(it.value.id, it.pendingChange) },
            ),
        )
        assertEquals(4, cleared)
        val stored = device.stored(
            SyncIds(setOf("c1", "c2"), setOf("a1", "a2"), setOf("s1", "s2"), setOf("t1", "t2")),
        )
        val rows: Map<String, SyncRecord<Any>> = buildMap {
            stored.categories.forEach { put(it.value.id, it) }
            stored.accounts.forEach { put(it.value.id, it) }
            stored.series.forEach { put(it.value.id, it) }
            stored.transactions.forEach { put(it.value.id, it) }
        }
        listOf("c1", "a1", "s1", "t1").forEach { id ->
            val row = assertNotNull(rows[id])
            assertEquals(listOf(at(9_000), 40L, 0L), listOf(row.deletedAt, row.version, row.pendingChange))
        }
        listOf("c2", "a2", "s2", "t2").forEach { id ->
            val row = assertNotNull(rows[id])
            assertEquals(listOf(null, 0L, 2L), listOf(row.deletedAt, row.version, row.pendingChange))
        }
    }

    @Test
    fun serverBatchWaitsForTheSeriesExclusion() = contract { signed ->
        val device = signed.device
        val owner = device.store.owner()
        val applied = CompletableDeferred<Unit>()
        device.series.exclusively {
            launch {
                device.store.applyFromServer(owner, SyncIds()) {
                    ServerDecision(ServerWrites(cursor = "cursor-w"), Unit)
                }
                applied.complete(Unit)
            }
            delay(HOLD_MS)
            assertFalse(applied.isCompleted)
        }
        withTimeout(WAIT_MS) { applied.await() }
        assertEquals("cursor-w", device.store.readState().cursor)
    }

    @Test
    fun anotherUserStartsEmptyAndRefusesWritesOfTheFirst() = contract { signed ->
        val device = signed.device
        val first = device.store.owner()
        device.accounts.upsert(account("a1"))
        val sent = device.pending().accounts.map { SentRow(it.value.id, it.pendingChange, 9) }
        signed.switchUser()
        assertTrue(device.accounts.observeAll().first().isEmpty())
        device.accounts.upsert(account("a-of-the-other"))
        assertNull(
            device.store.applyFromServer(first, SyncIds()) {
                ServerDecision(ServerWrites(cursor = "cursor-x"), Unit)
            },
        )
        assertNull(device.store.confirmSent(first, SentRows(accounts = sent)))
        assertNull(device.data.importData<Unit>(first) { error("not read") })
        assertFalse(device.store.recordSuccess(first, at(10)))
        assertFalse(device.store.recordFailure(first, at(11), "NETWORK"))
        assertEquals(listOf("a-of-the-other"), device.pending().ids())
        assertEquals(1L, device.pending().accounts.single().pendingChange)
        assertNull(device.store.readState().cursor)
        assertNull(device.store.readState().lastAttemptAt)
    }

    @Test
    fun stateKeepsTheLastSuccessAndAShortErrorCode() = contract { signed ->
        val device = signed.device
        val owner = device.store.owner()
        assertNull(device.store.readState().lastSuccessAt)
        assertTrue(device.store.recordSuccess(owner, at(2_000)))
        assertTrue(device.store.recordFailure(owner, at(3_000), "X".repeat(500)))
        val failed = device.store.readState()
        assertEquals(at(2_000), failed.lastSuccessAt)
        assertEquals(at(3_000), failed.lastAttemptAt)
        assertEquals(MAX_CODE, failed.lastErrorCode?.length)
        assertTrue(device.store.recordSuccess(owner, at(4_000)))
        assertNull(device.store.readState().lastErrorCode)
    }

    @Test
    fun writesInParallelAreAllKept() = contract { signed ->
        val device = signed.device
        (1..PARALLEL).flatMap { index ->
            listOf(
                launch { device.accounts.upsert(account("a$index")) },
                launch { device.categories.upsert(category("c$index")) },
                launch { device.transactions.upsert(expense("same", description = "$index")) },
            )
        }.joinAll()
        assertEquals(PARALLEL, device.accounts.observeAll().first().size)
        assertEquals(PARALLEL, device.categories.observeAll().first().size)
        assertEquals(PARALLEL.toLong(), device.pending().transactions.single().pendingChange)
    }

    @Test
    fun aRepeatedIdInOneWriteCountsEveryUpsertAndKeepsTheFirstInsert() = contract { signed ->
        val device = signed.device
        device.categories.insertMissing(listOf(category("c1"), category("c1").copy(name = "Second")))
        assertEquals("Category c1", device.categories.get("c1")?.name)
        assertEquals(1L, device.pending().categories.single().pendingChange)
        val upserts = listOf(expense("t1", description = "first"), expense("t1", description = "last"))
        device.series.apply(SeriesWrite(series("s1"), upserts = upserts, at = at(1)))
        assertEquals("last", device.transactions.get("t1")?.description)
        assertEquals(2L, device.pending().transactions.single().pendingChange)
        val row = SentRow("t1", 2, 7)
        assertEquals(1, device.store.confirmSent(device.store.owner(), SentRows(transactions = listOf(row, row))))
        assertTrue(device.pending().transactions.isEmpty())
        assertEquals(7L, device.stored(SyncIds(transactions = setOf("t1"))).transactions.single().version)
    }

    @Test
    fun aCollectorOfTheFirstUserNeverSeesItsRowsAfterTheSwitch() = contract { signed ->
        val device = signed.device
        val emitted = Channel<List<String>>(Channel.UNLIMITED)
        val collecting = launch {
            device.accounts.observeAll().collect { accounts -> emitted.send(accounts.map { it.id }) }
        }
        try {
            withTimeout(WAIT_MS) {
                assertEquals(emptyList(), emitted.receive())
                device.accounts.upsert(account("a1"))
                do {
                    val ids = emitted.receive()
                } while (ids != listOf("a1"))
                signed.switchUser()
                device.accounts.upsert(account("b1"))
                do {
                    val ids = emitted.receive()
                    assertFalse("a1" in ids, "row of the first user seen: $ids")
                } while (ids != listOf("b1"))
            }
        } finally {
            collecting.cancelAndJoin()
        }
    }

    @Test
    fun anImportThatBreaksHalfwayWritesNothing() = contract { signed ->
        val device = signed.device
        val rows = object : AbstractList<ImportRow<FinancialTransaction>>() {
            override val size = 2

            override fun get(index: Int) =
                if (index == 0) ImportRow(expense("t1"), restore = false) else error("broken")
        }
        val writes = ImportWrites(
            accounts = listOf(ImportRow(account("a1"), restore = false)),
            categories = listOf(ImportRow(category("c1"), restore = false)),
            transactions = rows,
            at = at(1),
        )
        val failed = runCatching {
            device.data.importData(device.store.owner()) { ImportDecision(writes, Unit) }
        }.isFailure
        assertTrue(failed)
        assertTrue(device.accounts.observeAll().first().isEmpty())
        assertTrue(device.categories.observeAll().first().isEmpty())
        assertTrue(device.transactions.observeAll().first().isEmpty())
        assertTrue(device.pending().ids().isEmpty())
    }

    private suspend fun FinanceDevice.pending() = store.readPending(limit = 1_000)

    private fun PendingBatch.ids() = categories.map { it.value.id } + tags.map { it.value.id } + accounts.map { it.value.id } +
        series.map { it.value.id } + transactions.map { it.value.id }

    private suspend fun FinanceDevice.sendEverything(version: Long = 10): Int? {
        val pending = pending()
        return store.confirmSent(
            store.owner(),
            SentRows(
                categories = pending.categories.map { SentRow(it.value.id, it.pendingChange, version) },
                tags = pending.tags.map { SentRow(it.value.id, it.pendingChange, version) },
                accounts = pending.accounts.map { SentRow(it.value.id, it.pendingChange, version) },
                series = pending.series.map { SentRow(it.value.id, it.pendingChange, version) },
                transactions = pending.transactions.map { SentRow(it.value.id, it.pendingChange, version) },
            ),
        )
    }

    private suspend fun FinanceDevice.serverWrites(writes: ServerWrites) {
        store.applyFromServer(store.owner(), SyncIds()) { ServerDecision(writes, Unit) }
    }

    private suspend fun FinanceDevice.stored(ids: SyncIds): SyncSnapshot =
        assertNotNull(store.applyFromServer(store.owner(), ids) { ServerDecision(ServerWrites(), it) })

    private suspend fun FinanceDevice.seedBeforeState() {
        accounts.upsert(account("a1", name = BEFORE))
        transactions.upsert(expense("p1", description = BEFORE))
        transactions.upsert(expense("p2", description = BEFORE))
    }

    private suspend fun CoroutineScope.writesAreSeenWhole(device: FinanceDevice, write: suspend () -> Unit) {
        val emitted = Channel<LedgerReading>(Channel.UNLIMITED)
        val collecting = launch { device.ledger.observe().collect { emitted.send(it) } }
        try {
            withTimeout(WAIT_MS) {
                assertEquals(setOf(BEFORE), emitted.receive().marks())
                write()
                do {
                    val marks = emitted.receive().marks()
                    assertTrue(marks == setOf(BEFORE) || marks == setOf(AFTER), "half-applied write seen: $marks")
                } while (marks != setOf(AFTER))
            }
        } finally {
            collecting.cancelAndJoin()
        }
    }

    private fun LedgerReading.marks() = (accounts.map { it.name } + transactions.map { it.description }).toSet()

    private fun at(millis: Long) = Instant.fromEpochMilliseconds(millis)

    private fun account(id: String, name: String = "Account $id", created: Long = 1) = FinancialAccount(
        id = id,
        name = name,
        sigla = "AC",
        kind = AccountKind.CHECKING,
        openingBalanceCents = 0,
        openingDate = LocalDate(2026, 1, 1),
        createdAt = at(created),
        updatedAt = at(1),
    )

    private fun category(id: String) =
        Category(id, "Category $id", "CA", CategoryFlow.EXPENSE, createdAt = at(1), updatedAt = at(1))

    private fun tag(id: String, name: String = "Tag $id") = Tag(id, name, at(1), at(1))

    private fun series(id: String, created: Long = 1) = TransactionSeries(
        id = id,
        kind = SeriesKind.MONTHLY,
        accountId = "a1",
        categoryId = "c1",
        amountCents = -1_000,
        startDate = LocalDate(2026, 6, 1),
        createdAt = at(created),
        updatedAt = at(1),
    )

    private fun expense(
        id: String,
        accountId: String = "a1",
        date: String = "2026-06-10",
        created: Long = 1,
        description: String = "",
        seriesId: String? = null,
    ) = FinancialTransaction(
        id = id,
        type = TransactionType.EXPENSE,
        amountCents = -1_000,
        date = LocalDate.parse(date),
        accountId = accountId,
        categoryId = "c1",
        description = description,
        seriesId = seriesId,
        createdAt = at(created),
        updatedAt = at(1),
    )

    private fun transfer(id: String, from: String, to: String, date: String = "2026-06-10", created: Long = 1) =
        expense(id, from, date, created).copy(
            type = TransactionType.TRANSFER,
            counterAccountId = to,
            categoryId = null,
        )

    private fun occurrence(seriesId: String, month: YearMonth) =
        expense("$seriesId@$month", date = "$month-01", seriesId = seriesId).copy(occurrenceMonth = month)

    private companion object {
        const val WAIT_MS = 10_000L
        const val HOLD_MS = 300L
        const val MAX_CODE = 64
        const val PAGE = 3_000
        const val PARALLEL = 50
        const val BEFORE = "Before"
        const val AFTER = "After"
    }
}
