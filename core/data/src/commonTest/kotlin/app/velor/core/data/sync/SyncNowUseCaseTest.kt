package app.velor.core.data.sync

import app.velor.core.domain.finance.sync.PendingByType
import app.velor.core.domain.finance.sync.SyncRemoteException
import app.velor.core.domain.finance.sync.SyncTable
import app.velor.core.domain.finance.usecase.SyncNowUseCase
import app.velor.core.domain.finance.usecase.SyncOutcome
import app.velor.core.testing.finance.FakeSyncServer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class SyncNowUseCaseTest {

    private val server = FakeSyncServer()
    private val device = SyncDevice(server)
    private val store = device.store
    private val remote = device.remote

    @Test
    fun theLotsHaveAtMost500RowsInDependencyOrder() = runTest {
        repeat(3) { store.categories.save(category("c$it")) }
        repeat(600) { store.accounts.save(account("a$it")) }

        val outcome = device.sync()

        assertIs<SyncOutcome.Completed>(outcome)
        assertEquals(listOf(500, 103), remote.pushes.map { it.first.size })
        assertEquals(3, remote.pushes.first().first.categories.size)
        assertEquals(0, store.pendingCount)
    }

    @Test
    fun theBodyLimitCutsALotBeforeThe500Rows() = runTest {
        repeat(100) { store.categories.save(category("c$it", name = "x".repeat(10_000))) }

        device.sync()

        assertTrue(remote.pushes.size > 3)
        assertTrue(remote.pushes.all { it.first.size < 100 })
        assertEquals(0, store.pendingCount)
    }

    @Test
    fun baseVersionAndGeneratedFollowTheLocalRow() = runTest {
        store.accounts.seed(account("sent"), version = 7)
        store.accounts.save(account("sent", name = "Edited", updated = 5))
        store.accounts.save(account("new"))
        store.categories.save(category("default", systemKey = "food"))
        store.categories.save(category("edited", systemKey = "pets", created = 1, updated = 3))
        store.transactions.save(occurrence("generated"))
        store.transactions.save(occurrence("changed", created = 1, updated = 4))

        device.sync()

        val push = remote.pushes.first().first
        assertEquals(7L, push.accounts.single { it.value.id == "sent" }.baseVersion)
        assertNull(push.accounts.single { it.value.id == "new" }.baseVersion)
        assertEquals(listOf(true, false), push.categories.map { it.generated })
        assertEquals(listOf(true, false), push.transactions.map { it.generated })
    }

    @Test
    fun anAcceptedRowGetsTheServerVersionAndItsPendingMarkCleared() = runTest {
        store.accounts.save(account("a"))

        device.sync()

        assertEquals(server.row(SyncTable.ACCOUNT, "a")?.version, store.accounts["a"]?.version)
        assertEquals(0L, store.accounts["a"]?.pending)
    }

    @Test
    fun anIgnoredGeneratedRowClearsItsMarkAndTheServerRowArrivesInThePull() = runTest {
        val other = SyncDevice(server, "other")
        other.store.categories.save(category("food", name = "From other", systemKey = "food", updated = 9))
        other.sync()
        store.categories.save(category("food", name = "Mine", systemKey = "food"))
        store.saveCursor("0")

        device.sync()

        assertEquals("From other", store.categories["food"]?.value?.name)
        assertEquals(0L, store.categories["food"]?.pending)
    }

    @Test
    fun anInvalidRowStaysPendingWithoutBlockingTheOthers() = runTest {
        store.accounts.save(account("bad"))
        store.accounts.save(account("good"))
        server.invalidIds += "bad"

        val outcome = device.sync()

        assertIs<SyncOutcome.Completed>(outcome)
        assertEquals(listOf("bad"), outcome.rejected.map { it.id })
        assertEquals("name:INVALID_VALUE", outcome.rejected.single().problems.single().let { it.field + ":" + it.code })
        assertEquals(1L, store.accounts["bad"]?.pending)
        assertEquals(0L, store.accounts["good"]?.pending)
        assertEquals(SyncNowUseCase.CODE_INVALID_ITEMS, store.readState().lastErrorCode)
        assertEquals(1, remote.pushes.count { it.first.accounts.any { change -> change.value.id == "bad" } })
    }

    @Test
    fun anInvalidRowIsUnsendableAfterARunAndTheRestIsSendable() = runTest {
        store.accounts.save(account("bad"))
        store.accounts.save(account("good"))
        server.invalidIds += "bad"
        assertEquals(0, device.observePending().first().unsendable)

        device.sync()

        val pending = device.observePending().first()
        assertEquals(1, pending.total)
        assertEquals(1, pending.unsendable)
        assertEquals(0, pending.sendable)
    }

    @Test
    fun aNewLocalChangeIsSendableWhileTheStuckRowsStayUnsendable() = runTest {
        store.accounts.save(account("bad"))
        server.invalidIds += "bad"
        device.sync()

        store.accounts.save(account("new"))

        val pending = device.observePending().first()
        assertEquals(2, pending.total)
        assertEquals(1, pending.unsendable)
        assertEquals(1, pending.sendable)
    }

    @Test
    fun theBreakdownCountsEntriesAccountsAndCategoriesThatARunCanStillSend() = runTest {
        store.categories.save(category("c1"))
        store.accounts.save(account("a1"))
        store.accounts.save(account("a2"))
        store.transactions.save(occurrence("t1"))
        store.transactions.save(occurrence("t2"))
        store.transactions.save(occurrence("t3"))

        val pending = device.observePending().first()

        assertEquals(PendingByType(entries = 3, accounts = 2, categories = 1), pending.byType)
    }

    @Test
    fun theBreakdownLeavesOutTheRowsTheServerRefused() = runTest {
        store.accounts.save(account("bad"))
        store.accounts.save(account("good"))
        server.invalidIds += "bad"
        device.sync()
        store.accounts.save(account("good"))

        val pending = device.observePending().first()

        assertEquals(PendingByType(accounts = 1), pending.byType)
    }

    @Test
    fun withoutInternetNothingIsSentAndTheRunNeverShowsAsRunning() = runTest {
        store.accounts.save(account("a"))
        device.online = false
        val seen = mutableListOf<Boolean>()
        val observer = UnconfinedTestDispatcher(testScheduler)
        backgroundScope.launch(observer) { device.engine.isRunning.collect { seen += it } }

        assertEquals(SyncOutcome.Offline, device.sync())
        assertEquals(SyncOutcome.Offline, device.sync())

        assertEquals(listOf(false), seen)
        assertTrue(remote.pushes.isEmpty())
        assertTrue(remote.pulls.isEmpty())
        assertEquals(0, device.occurrencesCompleted)
        assertNull(store.readState().lastErrorCode)
        assertEquals(1, store.pendingCount)
    }

    @Test
    fun theRunStartsAgainOnceTheInternetIsBack() = runTest {
        store.accounts.save(account("a"))
        device.online = false
        device.sync()

        device.online = true

        assertIs<SyncOutcome.Completed>(device.sync())
        assertEquals(0, store.pendingCount)
        assertEquals(1, remote.pushes.size)
    }

    @Test
    fun `GIVEN no call yet WHEN calls end THEN the finished generation is the one each call started with`() =
        runTest {
            assertNull(device.engine.finishedGeneration.value)

            device.online = false
            device.sync()

            assertEquals(1L, device.engine.finishedGeneration.value)

            device.online = true
            remote.onPull = { device.generation.value = 2L }
            device.sync()

            assertEquals(1L, device.engine.finishedGeneration.value)

            device.sync()

            assertEquals(2L, device.engine.finishedGeneration.value)
        }

    @Test
    fun `GIVEN a run of the previous user WHEN a call joins it THEN it runs its own right after`() = runTest {
        val release = CompletableDeferred<Unit>()
        remote.onPull = { release.await() }
        val previous = async { device.sync() }
        runCurrent()

        store.userId = "user-2"
        device.generation.value = 2L
        val joined = async { device.sync() }
        runCurrent()
        remote.onPull = {}
        release.complete(Unit)

        assertEquals(SyncOutcome.OwnerChanged, previous.await())
        assertIs<SyncOutcome.Completed>(joined.await())
        assertEquals(2L, device.engine.finishedGeneration.value)
    }

    @Test
    fun `GIVEN a run that is cancelled WHEN it ends THEN its generation counts as finished`() = runTest {
        val never = CompletableDeferred<Unit>()
        remote.onPull = { never.await() }
        val run = launch { device.sync() }
        runCurrent()

        assertNull(device.engine.finishedGeneration.value)

        run.cancel()
        runCurrent()

        assertEquals(1L, device.engine.finishedGeneration.value)
    }

    @Test
    fun aCallThatJoinsARunningOneIsNotCutByTheInternetDropping() = runTest {
        store.accounts.save(account("a"))
        val release = CompletableDeferred<Unit>()
        remote.onPush = { release.await() }
        val first = async { device.sync() }
        runCurrent()

        device.online = false
        val second = async { device.sync() }
        runCurrent()
        release.complete(Unit)

        assertIs<SyncOutcome.Completed>(first.await())
        assertIs<SyncOutcome.Completed>(second.await())
    }

    @Test
    fun aLotWhoseAnswerWasLostIsSentAgainWithTheSameKey() = runTest {
        store.accounts.save(account("a"))
        remote.loseNextAnswer = true

        assertEquals(SyncOutcome.Offline, device.sync())
        assertEquals(SyncNowUseCase.CODE_NETWORK, store.readState().lastErrorCode)
        assertIs<SyncOutcome.Completed>(device.sync())

        assertEquals(2, remote.pushes.size)
        assertEquals(remote.pushes[0].second, remote.pushes[1].second)
        assertEquals(1, server.applied)
    }

    @Test
    fun aLotEditedAfterAFailureGetsANewKey() = runTest {
        store.accounts.save(account("a"))
        store.saveCursor("0")
        remote.failures += SyncRemoteException.Network()
        device.sync()
        store.accounts.save(account("a", name = "Changed"))

        device.sync()

        assertNotEquals(remote.pushes[0].second, remote.pushes[1].second)
    }

    @Test
    fun aReusedKeyIsRetriedOnceWithANewOne() = runTest {
        store.accounts.save(account("a"))
        store.saveCursor("0")
        remote.failures += SyncRemoteException.KeyReused()

        assertIs<SyncOutcome.Completed>(device.sync())
        assertEquals(2, remote.pushes.size)
        assertNotEquals(remote.pushes[0].second, remote.pushes[1].second)
    }

    @Test
    fun theUndoOfADeletionAlreadySentUsesTheVersionOfTheDeletionAsBase() = runTest {
        store.accounts.save(account("a"))
        device.sync()
        store.accounts.delete("a", at(50))
        device.sync()
        val deletionVersion = server.row(SyncTable.ACCOUNT, "a")?.version

        store.accounts.restore("a")
        device.sync()

        assertEquals(deletionVersion, remote.pushes.last().first.accounts.single().baseVersion)
        assertNull(server.row(SyncTable.ACCOUNT, "a")?.deletedAt)
        assertNull(store.accounts["a"]?.deletedAt)
    }

    @Test
    fun everythingIsSentBeforeThePullAndTheOccurrencesAreCompletedAfterIt() = runTest {
        store.accounts.save(account("a"))
        remote.onPush = { device.log += "push" }
        remote.onPull = { device.log += "pull" }

        device.sync()

        assertEquals(listOf("pull", "push", "pull", "complete"), device.log)
    }

    @Test
    fun `GIVEN no cursor and nothing to send WHEN it runs THEN it downloads the pages once`() = runTest {
        remote.onPush = { device.log += "push" }
        remote.onPull = { device.log += "pull" }

        assertIs<SyncOutcome.Completed>(device.sync())

        assertEquals(listOf("pull", "complete"), device.log)
    }

    @Test
    fun `GIVEN a stored cursor and nothing to send WHEN it runs THEN it pulls once`() = runTest {
        store.saveCursor("0")

        device.sync()

        assertEquals(listOf<String?>("0"), remote.pulls)
        assertTrue(remote.pushes.isEmpty())
    }

    @Test
    fun `GIVEN no cursor and a pending currency WHEN it runs THEN it pulls again after sending`() = runTest {
        remote.onPush = { device.log += "push" }
        remote.onPull = { device.log += "pull" }
        device.preference.choose("USD", at(10))

        device.sync()

        assertEquals(listOf("pull", "push", "pull", "complete"), device.log)
    }

    @Test
    fun `GIVEN no cursor and a refused row WHEN it runs THEN it pulls again after sending`() = runTest {
        remote.onPush = { device.log += "push" }
        remote.onPull = { device.log += "pull" }
        store.accounts.save(account("bad"))
        server.invalidIds += "bad"

        device.sync()

        assertEquals(listOf("pull", "push", "pull", "complete"), device.log)
    }

    @Test
    fun theOccurrencesAreNotCompletedWhenThePullFails() = runTest {
        remote.onPush = { device.log += "push" }
        remote.failures += SyncRemoteException.Network()

        device.sync()

        assertEquals(0, device.occurrencesCompleted)
    }

    @Test
    fun thePullFollowsThePagesAndSavesTheCursor() = runTest {
        val other = SyncDevice(server, "other")
        repeat(5) { other.store.accounts.save(account("a$it")) }
        other.sync()
        remote.pageSize = 2

        val outcome = device.sync()

        assertIs<SyncOutcome.Completed>(outcome)
        assertEquals(5, store.accounts.rows.size)
        assertEquals(listOf(null, "2", "4"), remote.pulls)
        assertEquals("5", store.readState().cursor)

        remote.pulls.clear()
        device.sync()
        assertEquals(listOf<String?>("5"), remote.pulls)
    }

    @Test
    fun aPullWithoutACursorFixesAWrongRowAndKeepsThePendingOne() = runTest {
        val other = SyncDevice(server, "other")
        other.store.transactions.save(occurrence("wrong").copy(settled = true))
        other.store.transactions.save(occurrence("mine"))
        other.sync()
        store.transactions.seed(occurrence("wrong"), checkNotNull(server.row(SyncTable.TRANSACTION, "wrong")).version)
        store.transactions.seed(occurrence("mine"), checkNotNull(server.row(SyncTable.TRANSACTION, "mine")).version)
        store.transactions.save(occurrence("mine", updated = 5).copy(settled = true))

        val outcome = device.sync()

        assertIs<SyncOutcome.Completed>(outcome)
        assertNull(remote.pulls.first())
        assertEquals(true, store.transactions["wrong"]?.value?.settled)
        assertEquals(true, store.transactions["mine"]?.value?.settled)
        assertEquals(0L, store.transactions["mine"]?.pending)
    }

    @Test
    fun aSuccessfulRunRecordsTheMomentAndClearsTheError() = runTest {
        remote.failures += SyncRemoteException.Network()
        device.sync()
        assertNull(store.readState().lastSuccessAt)

        device.sync()

        assertEquals(device.clock.now, store.readState().lastSuccessAt)
        assertNull(store.readState().lastErrorCode)
    }

    @Test
    fun `a pull that asks for an update writes nothing and keeps the cursor`() = runTest {
        val other = SyncDevice(server, "other")
        other.store.accounts.save(account("a"))
        other.sync()
        store.saveCursor("0")
        remote.onPull = { throw SyncRemoteException.UpdateRequired() }

        val outcome = device.sync()

        assertEquals(SyncOutcome.UpdateRequired, outcome)
        assertNull(store.accounts["a"])
        assertEquals("0", store.readState().cursor)
    }

    @Test
    fun eachRemoteFailureEndsInItsOwnOutcomeAndCode() = runTest {
        val cases = listOf(
            SyncRemoteException.InvalidSession() to (SyncOutcome.SessionInvalid to SyncNowUseCase.CODE_SESSION),
            SyncRemoteException.EmailNotVerified() to
                (SyncOutcome.EmailNotVerified to SyncNowUseCase.CODE_EMAIL_NOT_VERIFIED),
            SyncRemoteException.UpdateRequired() to (SyncOutcome.UpdateRequired to SyncNowUseCase.CODE_UPDATE_REQUIRED),
            SyncRemoteException.ServerFailure() to (SyncOutcome.ServerError to SyncNowUseCase.CODE_SERVER),
        )
        cases.forEach { (error, expected) ->
            remote.failures += error
            assertEquals(expected.first, device.sync())
            assertEquals(expected.second, store.readState().lastErrorCode)
        }
    }

    @Test
    fun tooManyRequestsWaitsForTheTimeTheServerAsked() = runTest {
        remote.failures += SyncRemoteException.TooManyRequests(30.seconds)

        val first = device.sync()
        assertEquals(30.seconds, assertIs<SyncOutcome.RateLimited>(first).retryAfter)
        val calls = remote.pulls.size + remote.pushes.size

        device.clock.now += 10.seconds
        assertEquals(20.seconds, assertIs<SyncOutcome.RateLimited>(device.sync()).retryAfter)
        assertEquals(calls, remote.pulls.size + remote.pushes.size)

        device.clock.now += 25.seconds
        assertIs<SyncOutcome.Completed>(device.sync())
    }

    @Test
    fun aUserSwitchDuringTheCallWritesNothing() = runTest {
        store.accounts.save(account("a"))
        remote.onPush = { store.userId = "user-2" }

        assertEquals(SyncOutcome.OwnerChanged, device.sync())

        assertNull(store.readState().lastSuccessAt)
        assertEquals(1L, store.accounts["a"]?.pending)
        assertEquals(0L, store.accounts["a"]?.version)
    }

    @Test
    fun aStorageThatIsNotReadyEndsTheRunWithoutTouchingTheServer() = runTest {
        store.unavailable = true

        assertEquals(SyncOutcome.StorageUnavailable, device.sync())
        assertTrue(remote.pushes.isEmpty() && remote.pulls.isEmpty())
    }

    @Test
    fun aCallDuringARunJoinsItInsteadOfStartingAnother() = runTest {
        val gate = CompletableDeferred<Unit>()
        remote.onPull = { gate.await() }

        val first = async { device.sync() }
        runCurrent()
        val second = async { device.sync() }
        runCurrent()
        gate.complete(Unit)

        assertIs<SyncOutcome.Completed>(first.await())
        assertIs<SyncOutcome.Completed>(second.await())
        assertEquals(1, remote.pulls.size)
        assertIs<SyncOutcome.Completed>(device.sync())
        assertEquals(2, remote.pulls.size)
    }

    @Test
    fun thePrincipalCurrencyGoesWithTheFirstLotAndComesBackToTheOtherDevice() = runTest {
        device.preference.choose("USD", at(10))

        device.sync()

        assertEquals("USD", remote.pushes.single().first.preferences?.principalCurrency)
        assertEquals(0L, device.preference.state?.pendingChange)
        val other = SyncDevice(server, "other")
        other.sync()
        assertEquals("USD", other.preference.state?.currency)
        assertNull(other.remote.pushes.firstOrNull()?.first?.preferences)
    }

    @Test
    fun aPendingPrincipalCurrencyStaysWhenTheServerHasAnother() = runTest {
        val other = SyncDevice(server, "other")
        other.preference.choose("EUR", at(10))
        other.sync()
        device.preference.choose("USD", at(20))

        device.sync()

        assertEquals("USD", server.preference?.principalCurrency)
        assertEquals("USD", device.preference.state?.currency)
        other.sync()
        assertEquals("USD", other.preference.state?.currency)
    }

    private suspend fun givenServerAccounts(count: Int = 5) {
        val other = SyncDevice(server, "other")
        repeat(count) { other.store.accounts.save(account("a$it")) }
        other.sync()
        remote.pageSize = 2
    }

    private fun observePages(): MutableList<Int> {
        val rowsAtEachPull = mutableListOf<Int>()
        remote.onPull = { rowsAtEachPull += store.accounts.rows.size }
        return rowsAtEachPull
    }

    @Test
    fun `GIVEN a stored cursor and several pages WHEN it runs THEN they are written at once with the last cursor`() =
        runTest {
            givenServerAccounts()
            store.saveCursor("0")
            val rowsAtEachPull = observePages()

            assertIs<SyncOutcome.Completed>(device.sync())

            assertEquals(listOf<String?>("0", "2", "4"), remote.pulls)
            assertEquals(listOf(0, 0, 0), rowsAtEachPull)
            assertEquals(1, device.applies)
            assertEquals(5, store.accounts.rows.size)
            assertEquals("5", store.readState().cursor)
        }

    @Test
    fun `GIVEN a stored cursor WHEN the second page fails THEN nothing is written and the cursor stays`() = runTest {
        givenServerAccounts()
        store.saveCursor("0")
        remote.onPull = { if (remote.pulls.size == 2) remote.failures += SyncRemoteException.Network() }

        assertEquals(SyncOutcome.Offline, device.sync())

        assertEquals(0, device.applies)
        assertTrue(store.accounts.rows.isEmpty())
        assertEquals("0", store.readState().cursor)
    }

    @Test
    fun `GIVEN no cursor and an empty database WHEN it runs THEN each page is written as it arrives`() = runTest {
        givenServerAccounts()
        val rowsAtEachPull = observePages()

        assertIs<SyncOutcome.Completed>(device.sync())

        assertEquals(listOf(0, 2, 4), rowsAtEachPull)
        assertEquals(3, device.applies)
    }

    @Test
    fun `GIVEN no cursor and records on the device WHEN it runs THEN the pages are written at once`() = runTest {
        givenServerAccounts()
        store.accounts.seed(account("mine"), version = 1)
        val rowsAtEachPull = observePages()

        assertIs<SyncOutcome.Completed>(device.sync())

        assertEquals(listOf(1, 1, 1), rowsAtEachPull)
        assertEquals(1, device.applies)
        assertEquals(6, store.accounts.rows.size)
        assertEquals("5", store.readState().cursor)
    }

    @Test
    fun `GIVEN a first run that failed WHEN it is retried with an empty database THEN the pages are written at once`() =
        runTest {
            givenServerAccounts()
            remote.failures += SyncRemoteException.Network()
            assertEquals(SyncOutcome.Offline, device.sync())
            val rowsAtEachPull = observePages()

            assertIs<SyncOutcome.Completed>(device.sync())

            assertEquals(listOf(0, 0, 0), rowsAtEachPull)
            assertEquals(1, device.applies)
            assertEquals(5, store.accounts.rows.size)
        }

    @Test
    fun `GIVEN a local write between pages WHEN the pages are written at once THEN it is preserved`() = runTest {
        givenServerAccounts()
        store.saveCursor("0")
        store.accounts.seed(account("a1"), checkNotNull(server.row(SyncTable.ACCOUNT, "a1")).version)
        remote.onPull = {
            if (remote.pulls.size == 2) {
                store.accounts.save(account("a1", name = "Edited here"))
                store.accounts.save(account("mine"))
            }
        }

        assertIs<SyncOutcome.Completed>(device.sync())

        assertEquals("Edited here", store.accounts["a1"]?.value?.name)
        assertEquals(1L, store.accounts["a1"]?.pending)
        assertEquals(1L, store.accounts["mine"]?.pending)
        assertEquals(6, store.accounts.rows.size)
    }

    private fun TestScope.newDataSignals(): List<Unit> {
        val signals = mutableListOf<Unit>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            device.engine.newData.collect { signals += it }
        }
        return signals
    }

    @Test
    fun `GIVEN an empty database WHEN pages arrive THEN no new data is announced`() = runTest {
        givenServerAccounts()
        val signals = newDataSignals()

        device.sync()

        assertEquals(0, signals.size)
    }

    @Test
    fun `GIVEN records on the device WHEN several pages bring news THEN it is announced once`() = runTest {
        givenServerAccounts()
        store.accounts.seed(account("mine"), version = 1)
        val signals = newDataSignals()

        device.sync()

        assertEquals(1, signals.size)
    }

    @Test
    fun `GIVEN nothing new on the server WHEN it runs again THEN nothing is announced`() = runTest {
        store.accounts.save(account("mine"))
        device.sync()
        val signals = newDataSignals()

        device.sync()

        assertEquals(0, signals.size)
    }

    @Test
    fun `GIVEN only another principal currency WHEN it runs THEN nothing is announced`() = runTest {
        store.accounts.save(account("mine"))
        device.sync()
        val other = SyncDevice(server, "other")
        other.preference.choose("EUR", at(10))
        other.sync()
        val signals = newDataSignals()

        device.sync()

        assertEquals(0, signals.size)
    }

    @Test
    fun `GIVEN news already written WHEN a later step fails THEN it is still announced`() = runTest {
        givenServerAccounts()
        store.accounts.save(account("mine"))
        remote.onPull = { if (remote.pulls.size == 4) remote.failures += SyncRemoteException.Network() }
        val signals = newDataSignals()

        assertEquals(SyncOutcome.Offline, device.sync())

        assertEquals(1, signals.size)
    }

    @Test
    fun `GIVEN news already written WHEN the user changes during the run THEN nothing is announced`() = runTest {
        givenServerAccounts()
        store.accounts.save(account("mine"))
        remote.onPush = { store.userId = "user-2" }
        val signals = newDataSignals()

        assertEquals(SyncOutcome.OwnerChanged, device.sync())

        assertEquals(0, signals.size)
    }

    @Test
    fun `GIVEN news in both pulls of a run WHEN it ends THEN it is announced once`() = runTest {
        val other = SyncDevice(server, "other")
        other.store.accounts.save(account("early"))
        other.sync()
        store.accounts.save(account("mine"))
        remote.onPull = {
            if (remote.pulls.size == 2) {
                other.store.accounts.save(account("late"))
                other.sync()
            }
        }
        val signals = newDataSignals()

        device.sync()

        assertEquals(2, device.applies)
        assertEquals(setOf("early", "late", "mine"), store.accounts.rows.keys)
        assertEquals(1, signals.size)
    }

    private suspend fun givenAnAccountDeletedOnAnotherDevice() {
        store.accounts.save(account("a"))
        store.accounts.save(account("kept"))
        device.sync()
        val other = SyncDevice(server, "other")
        other.sync()
        other.store.accounts.delete("a", at(10))
        other.sync()
    }

    @Test
    fun `GIVEN a row deleted elsewhere WHEN the edit sent here is ignored THEN it is announced`() = runTest {
        givenAnAccountDeletedOnAnotherDevice()
        store.accounts.save(account("a", name = "Edited", updated = 5))
        val signals = newDataSignals()

        device.sync()

        assertEquals(1, signals.size)
    }

    @Test
    fun `GIVEN a row deleted on both devices WHEN it runs THEN nothing is announced`() = runTest {
        givenAnAccountDeletedOnAnotherDevice()
        store.accounts.delete("a", at(20))
        val signals = newDataSignals()

        device.sync()

        assertEquals(0, signals.size)
    }

    @Test
    fun `GIVEN an ignored edit of a deleted row WHEN the pull fails THEN it is still announced`() = runTest {
        givenAnAccountDeletedOnAnotherDevice()
        store.accounts.save(account("a", name = "Edited", updated = 5))
        remote.onPull = { remote.failures += SyncRemoteException.Network() }
        val signals = newDataSignals()

        assertEquals(SyncOutcome.Offline, device.sync())

        assertEquals(1, signals.size)
    }
}
