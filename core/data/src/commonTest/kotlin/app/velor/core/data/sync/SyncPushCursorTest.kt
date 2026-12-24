package app.velor.core.data.sync

import app.velor.core.domain.finance.sync.SyncRemoteException
import app.velor.core.domain.finance.sync.SyncTable
import app.velor.core.domain.finance.usecase.SyncOutcome
import app.velor.core.testing.finance.FakeSyncServer
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SyncPushCursorTest {

    private val server = FakeSyncServer()
    private val device = SyncDevice(server)
    private val store = device.store
    private val remote = device.remote
    private val other = SyncDevice(server, "other")

    private suspend fun received() = assertIs<SyncOutcome.Completed>(device.sync()).received

    @Test
    fun aSingleLotIsNotDownloadedBack() = runTest {
        device.sync()
        store.accounts.save(account("a"))

        assertEquals(0, received())

        assertEquals("0", remote.pushes.single().first.pullCursor)
        assertEquals("1", store.readState().cursor)
    }

    @Test
    fun everyLotSendsTheCursorOfThePreviousAnswer() = runTest {
        repeat(1_100) { store.accounts.save(account("a$it")) }

        assertEquals(0, received())

        assertEquals(listOf("0", "500", "1000"), remote.pushes.map { it.first.pullCursor })
        assertEquals(listOf<String?>(null, "1100"), remote.pulls)
        assertEquals("1100", store.readState().cursor)
    }

    @Test
    fun withoutAStoredCursorAPullRunsBeforeTheFirstPush() = runTest {
        other.store.accounts.save(account("theirs"))
        other.sync()
        store.accounts.save(account("mine"))
        remote.onPush = { device.log += "push" }
        remote.onPull = { device.log += "pull" }

        assertEquals(1, received())

        assertEquals(listOf("pull", "push", "pull", "complete"), device.log)
        assertEquals("1", remote.pushes.single().first.pullCursor)
        assertNotNull(store.accounts["theirs"])
    }

    @Test
    fun withoutAStoredCursorAndNothingToSendThereIsASinglePull() = runTest {
        device.sync()

        assertEquals(1, remote.pulls.size)
    }

    @Test
    fun aNullNextCursorInTheMiddleKeepsTheCursorAndThePullBringsTheRest() = runTest {
        device.sync()
        repeat(1_100) { store.accounts.save(account("a$it")) }
        var lots = 0
        remote.onPush = {
            if (++lots == 2) {
                other.store.accounts.save(account("theirs"))
                other.sync()
            }
        }

        val received = received()

        assertEquals(listOf("0", "500", "500"), remote.pushes.map { it.first.pullCursor })
        assertEquals(listOf(null, "500", "1000"), remote.pulls)
        assertEquals(601, received)
        assertNotNull(store.accounts["theirs"])
        assertEquals(0, store.pendingCount)
    }

    @Test
    fun aRowOfAnotherDeviceWrittenSinceTheLastPullIsNotSkipped() = runTest {
        device.sync()
        other.store.accounts.save(account("theirs"))
        other.sync()
        store.accounts.save(account("mine"))

        assertEquals(2, received())

        assertEquals("0", remote.pulls.last())
        assertNotNull(store.accounts["theirs"])
    }

    @Test
    fun aCursorThatChangedBetweenTheSendAndTheAnswerIsNotReplaced() = runTest {
        device.sync()
        store.accounts.save(account("a"))
        remote.onPush = { store.saveCursor("9") }

        device.sync()

        assertEquals("9", remote.pulls.last())
    }

    @Test
    fun anOwnerThatChangedDuringThePushKeepsTheCursor() = runTest {
        device.sync()
        store.accounts.save(account("a"))
        remote.onPush = { store.userId = "user-2" }

        assertEquals(SyncOutcome.OwnerChanged, device.sync())

        assertEquals("0", store.readState().cursor)
        assertEquals(1L, store.accounts["a"]?.pending)
    }

    @Test
    fun aRetryWithTheSameCursorReusesTheKeyAndAnotherCursorGetsANewOne() = runTest {
        device.sync()
        store.accounts.save(account("a"))
        remote.failures += SyncRemoteException.Network()
        device.sync()
        remote.failures += SyncRemoteException.Network()
        device.sync()
        store.saveCursor("9")
        device.sync()

        val keys = remote.pushes.map { it.second }
        assertEquals(keys[0], keys[1])
        assertNotEquals(keys[1], keys[2])
    }

    @Test
    fun anIgnoredDeletionIsAppliedToARowThatDidNotChange() = runTest {
        other.store.accounts.save(account("a"))
        other.sync()
        device.sync()
        other.store.accounts.delete("a", at(50))
        other.sync()
        val deletion = server.row(SyncTable.ACCOUNT, "a")?.version
        store.accounts.save(account("a", name = "Edited"))
        store.saveCursor(deletion.toString())

        device.sync()

        assertEquals(device.clock.now, store.accounts["a"]?.deletedAt)
        assertEquals(deletion, store.accounts["a"]?.version)
        assertEquals(0L, store.accounts["a"]?.pending)
        assertEquals("Edited", store.accounts["a"]?.value?.name)
    }

    @Test
    fun anIgnoredDeletionLeavesARowThatChangedUntouchedAndItIsSentAgain() = runTest {
        other.store.accounts.save(account("a"))
        other.sync()
        device.sync()
        val seen = store.accounts["a"]?.version
        other.store.accounts.delete("a", at(50))
        other.sync()
        store.accounts.save(account("a", name = "Edited"))
        store.saveCursor(server.row(SyncTable.ACCOUNT, "a")?.version.toString())
        var lots = 0
        remote.onPush = { if (++lots == 1) store.accounts.save(account("a", name = "Edited again")) }

        device.sync()

        assertEquals(listOf(seen, seen), remote.pushes.map { it.first.accounts.single().baseVersion })
        assertNotNull(store.accounts["a"]?.deletedAt)
        assertEquals("Edited again", store.accounts["a"]?.value?.name)
    }

    @Test
    fun aPendingGeneratedRowNeverEditedIsReplacedByTheServerRowBeforeBeingSent() = runTest {
        other.store.categories.save(category("food", name = "From other", systemKey = "food", updated = 9))
        other.sync()
        store.categories.save(category("food", name = "Mine", systemKey = "food"))

        device.sync()

        assertEquals("From other", store.categories["food"]?.value?.name)
        assertTrue(remote.pushes.isEmpty())
        assertNull(store.categories["food"]?.deletedAt)
    }
}
