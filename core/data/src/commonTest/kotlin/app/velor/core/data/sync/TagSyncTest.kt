package app.velor.core.data.sync

import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.sync.SyncTable
import app.velor.core.testing.finance.FakeSyncServer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private fun tag(id: String, name: String = "Tag $id") = Tag(id, name, at(1), at(1))

class TagSyncTest {

    private val server = FakeSyncServer()
    private val first = SyncDevice(server, "first")
    private val second = SyncDevice(server, "second")

    private fun tagged(id: String, vararg tagIds: String) = occurrence(id).copy(tagIds = tagIds.toList())

    @Test
    fun twoDevicesExchangeTagsAndTheirLinks() = runTest {
        first.store.tags.save(tag("g1"))
        first.store.transactions.save(tagged("t1", "g1"))
        second.store.tags.save(tag("g2"))

        first.sync()
        second.sync()
        first.sync()

        listOf(first, second).forEach { device ->
            assertEquals(setOf("g1", "g2"), device.store.tags.rows.keys)
            assertEquals(listOf("g1"), device.store.transactions["t1"]?.value?.tagIds)
            assertEquals(0, device.store.pendingCount)
        }
        assertNotNull(server.row(SyncTable.TAG, "g2"))
    }

    @Test
    fun deletingAndRestoringATagTravelsWithoutResendingTheEntries() = runTest {
        first.store.tags.save(tag("g1"))
        first.store.transactions.save(tagged("t1", "g1"))
        first.sync()
        second.sync()
        val entryVersion = server.row(SyncTable.TRANSACTION, "t1")?.version

        first.store.tags.delete("g1", at(50))
        assertEquals(setOf("g1"), first.store.observePendingIds().first().tags)
        assertEquals(emptySet(), first.store.observePendingIds().first().transactions)
        first.sync()
        second.sync()

        assertNotNull(second.store.tags["g1"]?.deletedAt)
        assertEquals(listOf("g1"), second.store.transactions["t1"]?.value?.tagIds)

        second.store.tags.restore("g1")
        second.sync()
        first.sync()

        assertNull(server.row(SyncTable.TAG, "g1")?.deletedAt)
        assertNull(first.store.tags["g1"]?.deletedAt)
        assertEquals(entryVersion, server.row(SyncTable.TRANSACTION, "t1")?.version)
    }

    @Test
    fun aDeletedTagStaysDeletedAgainstAnOlderRenameElsewhere() = runTest {
        first.store.tags.save(tag("g1"))
        first.sync()
        second.sync()
        first.store.tags.delete("g1", at(50))
        second.store.tags.save(tag("g1", "Renamed"))

        first.sync()
        second.sync()

        assertNotNull(server.row(SyncTable.TAG, "g1")?.deletedAt)
        assertNotNull(second.store.tags["g1"]?.deletedAt)
        assertEquals(0, second.store.pendingCount)
    }

    @Test
    fun tagsGoAfterCategoriesAndBeforeAccounts() = runTest {
        first.store.transactions.save(tagged("t1", "g1"))
        first.store.accounts.save(account("a1"))
        first.store.tags.save(tag("g1"))
        first.store.categories.save(category("c1"))

        first.sync()

        val order = listOf(SyncTable.CATEGORY to "c1", SyncTable.TAG to "g1", SyncTable.ACCOUNT to "a1",
            SyncTable.TRANSACTION to "t1")
        val versions = order.map { (table, id) -> server.row(table, id)!!.version }
        assertEquals(versions.sorted(), versions)
    }
}
