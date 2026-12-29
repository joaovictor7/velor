package app.velor.core.data.sync

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.sync.ServerRecord
import app.velor.core.domain.finance.sync.SyncPage
import app.velor.core.domain.finance.sync.SyncRecord
import app.velor.core.domain.finance.sync.SyncSnapshot
import app.velor.core.domain.finance.sync.joinServerPage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SyncJoinTest {

    private fun snapshot(
        accounts: List<SyncRecord<FinancialAccount>> = emptyList(),
        categories: List<SyncRecord<Category>> = emptyList(),
    ) = SyncSnapshot(categories, accounts, emptyList(), emptyList())

    private fun page(
        accounts: List<ServerRecord<FinancialAccount>> = emptyList(),
        categories: List<ServerRecord<Category>> = emptyList(),
    ) = SyncPage(categories = categories, accounts = accounts, nextCursor = "next", hasMore = false)

    private fun local(id: String, name: String, version: Long, pending: Long, deletedAt: Long? = null) =
        SyncRecord(account(id, name, updated = 5), deletedAt?.let(::at), version, pending)

    private fun server(id: String, name: String, version: Long, deletedAt: Long? = null) =
        ServerRecord(account(id, name, updated = 9), deletedAt?.let(::at), version)

    @Test
    fun aLocalRowWithoutPendingChangeTakesTheServerOne() {
        val decision = joinServerPage(
            snapshot(listOf(local("a", "Local", 3, 0))),
            page(listOf(server("a", "Server", 4))),
        )
        assertEquals("Server", decision.writes.accounts.single().value.name)
        assertEquals("next", decision.writes.cursor)
    }

    @Test
    fun aServerRowWithoutLocalRowIsWritten() {
        val decision = joinServerPage(snapshot(), page(listOf(server("a", "Server", 4))))
        assertEquals(1, decision.writes.accounts.size)
    }

    @Test
    fun aServerRowOlderThanTheLocalVersionIsIgnored() {
        val decision = joinServerPage(snapshot(listOf(local("a", "Local", 8, 0))), page(listOf(server("a", "Old", 4))))
        assertTrue(decision.writes.accounts.isEmpty())
    }

    @Test
    fun aPendingLocalRowStaysWhenTheServerRowIsLive() {
        val decision = joinServerPage(
            snapshot(listOf(local("a", "Local", 3, 2))),
            page(listOf(server("a", "Server", 4))),
        )
        assertTrue(decision.writes.accounts.isEmpty())
    }

    @Test
    fun aServerDeletionBeatsAnOlderPendingEdit() {
        val decision = joinServerPage(
            snapshot(listOf(local("a", "Edited", 3, 2))),
            page(listOf(server("a", "Gone", 4, deletedAt = 7))),
        )
        assertEquals(at(7), decision.writes.accounts.single().deletedAt)
    }

    @Test
    fun aPendingRestoreBasedOnTheDeletionVersionStays() {
        val decision = joinServerPage(
            snapshot(listOf(local("a", "Restored", 4, 1))),
            page(listOf(server("a", "Gone", 4, deletedAt = 7))),
        )
        assertTrue(decision.writes.accounts.isEmpty())
    }

    @Test
    fun aPendingRestoreOlderThanTheDeletionLoses() {
        val decision = joinServerPage(
            snapshot(listOf(local("a", "Restored", 2, 1))),
            page(listOf(server("a", "Gone", 4, deletedAt = 7))),
        )
        assertEquals(at(7), decision.writes.accounts.single().deletedAt)
    }

    @Test
    fun aGeneratedCategoryNeverEditedLosesToTheServer() {
        val generated = SyncRecord(category("c", "Local", systemKey = "food"), null, 0, 1)
        val incoming = ServerRecord(category("c", "Server", systemKey = "food", created = 1, updated = 8), null, 6)
        val decision = joinServerPage(snapshot(categories = listOf(generated)), page(categories = listOf(incoming)))
        assertEquals("Server", decision.writes.categories.single().value.name)
    }

    @Test
    fun aGeneratedCategoryThatWasEditedKeepsItsPendingChange() {
        val edited = SyncRecord(category("c", "Mine", systemKey = "food", created = 1, updated = 5), null, 0, 2)
        val incoming = ServerRecord(category("c", "Server", systemKey = "food"), null, 6)
        val decision = joinServerPage(snapshot(categories = listOf(edited)), page(categories = listOf(incoming)))
        assertTrue(decision.writes.categories.isEmpty())
    }

    private fun hasNews(
        local: List<SyncRecord<FinancialAccount>> = emptyList(),
        incoming: ServerRecord<FinancialAccount>,
    ) = joinServerPage(snapshot(local), page(listOf(incoming))).result

    @Test
    fun aRowTheDeviceDoesNotHaveIsNews() {
        assertTrue(hasNews(incoming = server("a", "Server", 4)))
    }

    @Test
    fun aGreaterVersionIsNews() {
        assertTrue(hasNews(listOf(local("a", "Local", 3, 0)), server("a", "Server", 4)))
    }

    @Test
    fun theEchoOfTheSameVersionIsNotNews() {
        assertFalse(hasNews(listOf(local("a", "Local", 4, 0)), server("a", "Local", 4)))
    }

    @Test
    fun theDeletionOfALiveRowIsNews() {
        assertTrue(hasNews(listOf(local("a", "Local", 3, 0)), server("a", "Gone", 4, deletedAt = 7)))
    }

    @Test
    fun theDeletionOfARowTheDeviceDoesNotHaveIsNotNews() {
        assertFalse(hasNews(incoming = server("a", "Gone", 4, deletedAt = 7)))
    }

    @Test
    fun theDeletionOfARowAlreadyDeletedIsNotNews() {
        assertFalse(hasNews(listOf(local("a", "Local", 3, 0, deletedAt = 6)), server("a", "Gone", 4, deletedAt = 7)))
    }

    @Test
    fun aServerRowTheJoinLeavesOutIsNotNews() {
        assertFalse(hasNews(listOf(local("a", "Local", 3, 2)), server("a", "Server", 4)))
    }

    @Test
    fun aMonthlyOccurrenceNeverEditedIsNotNews() {
        val incoming = SyncPage(
            transactions = listOf(ServerRecord(occurrence("s@2026-06"), null, 4)),
            nextCursor = "next",
            hasMore = false,
        )

        val decision = joinServerPage(snapshot(), incoming)

        assertEquals(1, decision.writes.transactions.size)
        assertFalse(decision.result)
    }

    @Test
    fun aDefaultCategoryNeverEditedIsNotNews() {
        val incoming = ServerRecord(category("c", "Food", systemKey = "food"), null, 6)

        val decision = joinServerPage(snapshot(), page(categories = listOf(incoming)))

        assertEquals(1, decision.writes.categories.size)
        assertFalse(decision.result)
    }

    @Test
    fun anEditedDefaultCategoryIsNews() {
        val incoming = ServerRecord(category("c", "Meals", systemKey = "food", created = 1, updated = 8), null, 6)

        assertTrue(joinServerPage(snapshot(), page(categories = listOf(incoming))).result)
    }

    @Test
    fun aServerDeletionOverAPendingLocalRowIsNews() {
        assertTrue(hasNews(listOf(local("a", "Edited", 3, 2)), server("a", "Gone", 4, deletedAt = 7)))
    }
}
