package app.velor.core.data.sync

import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.sync.SyncTable
import app.velor.core.domain.finance.usecase.SyncOutcome
import app.velor.core.testing.finance.FakeSyncServer
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class TwoDevicesSyncTest {

    private val server = FakeSyncServer()
    private val first = SyncDevice(server, "first")
    private val second = SyncDevice(server, "second")

    private suspend fun shared(id: String) {
        first.store.accounts.save(account(id, name = "Original"))
        first.sync()
        second.sync()
    }

    @Test
    fun theLastWriteToArriveWinsWhateverTheDeviceClockSays() = runTest {
        shared("a")
        first.store.accounts.save(account("a", name = "Edited by first", updated = 9_000))
        second.store.accounts.save(account("a", name = "Edited by second", updated = 2))

        first.sync()
        second.sync()
        first.sync()

        assertEquals("Edited by second", (server.row(SyncTable.ACCOUNT, "a")?.value as? FinancialAccount)?.name)
        assertEquals("Edited by second", first.store.accounts["a"]?.value?.name)
        assertEquals("Edited by second", second.store.accounts["a"]?.value?.name)
        assertEquals(0, first.store.pendingCount + second.store.pendingCount)
    }

    @Test
    fun aDeletionStaysDeletedAgainstAnOlderEditOnTheOtherDevice() = runTest {
        shared("a")
        first.store.accounts.delete("a", at(50))
        second.store.accounts.save(account("a", name = "Edited later on the other device", updated = 99))

        first.sync()
        second.sync()

        assertNotNull(server.row(SyncTable.ACCOUNT, "a")?.deletedAt)
        assertNotNull(second.store.accounts["a"]?.deletedAt)
        assertEquals(0L, second.store.accounts["a"]?.pending)
        first.sync()
        assertNotNull(first.store.accounts["a"]?.deletedAt)
    }

    @Test
    fun theUndoOfADeletionTheOtherDeviceSawRestoresTheRow() = runTest {
        shared("a")
        first.store.accounts.delete("a", at(50))
        first.sync()
        second.sync()

        second.store.accounts.restore("a")
        second.sync()
        first.sync()

        assertNull(server.row(SyncTable.ACCOUNT, "a")?.deletedAt)
        assertNull(first.store.accounts["a"]?.deletedAt)
    }

    @Test
    fun theFirstSyncOfTwoDevicesWithDataJoinsEverythingAndLosesNothing() = runTest {
        first.store.accounts.save(account("from-first"))
        second.store.accounts.save(account("from-second"))
        listOf(first, second).forEach { it.store.categories.save(category("food", systemKey = "food")) }

        first.sync()
        second.sync()
        first.sync()

        listOf(first, second).forEach { device ->
            assertEquals(setOf("from-first", "from-second"), device.store.accounts.rows.keys)
            assertEquals(setOf("food"), device.store.categories.rows.keys)
            assertEquals(0, device.store.pendingCount)
        }
    }

    @Test
    fun aGeneratedCategoryOfANewDeviceDoesNotUndoTheEditOfTheOther() = runTest {
        first.store.categories.save(category("food", name = "Groceries", systemKey = "food", created = 1, updated = 5))
        first.sync()
        second.store.categories.save(category("food", name = "Food", systemKey = "food"))

        val outcome = second.sync()

        assertIs<SyncOutcome.Completed>(outcome)
        assertEquals("Groceries", second.store.categories["food"]?.value?.name)
        assertEquals("Groceries", first.store.categories["food"]?.value?.name)
    }

    @Test
    fun aGeneratedOccurrenceDoesNotBringBackOneTheOtherDeviceDeleted() = runTest {
        first.store.transactions.save(occurrence("occurrence"))
        first.sync()
        first.store.transactions.delete("occurrence", at(70))
        first.sync()
        second.store.transactions.save(occurrence("occurrence"))

        second.sync()

        assertNotNull(server.row(SyncTable.TRANSACTION, "occurrence")?.deletedAt)
        assertNotNull(second.store.transactions["occurrence"]?.deletedAt)
        assertEquals(0, second.store.pendingCount)
    }
}
