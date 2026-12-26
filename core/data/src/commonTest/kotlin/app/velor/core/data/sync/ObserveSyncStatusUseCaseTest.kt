package app.velor.core.data.sync

import app.velor.core.domain.finance.sync.SYNC_STALE_AFTER
import app.velor.core.domain.finance.sync.SyncFailure
import app.velor.core.domain.finance.sync.SyncPhase
import app.velor.core.domain.finance.sync.needsSyncAttention
import app.velor.core.domain.finance.usecase.ObserveSyncStatusUseCase
import app.velor.core.domain.finance.usecase.SyncNowUseCase
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.testing.finance.FakeSyncServer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class ObserveSyncStatusUseCaseTest {

    private class Setup(auth: AuthState = verifiedUser(), keepsDataOnDevice: Boolean = true) {
        val device = SyncDevice(FakeSyncServer())
        val online = MutableStateFlow(true)
        val status = ObserveSyncStatusUseCase(
            FakeAuth(auth), device.store, device.engine, device.clock, online, keepsDataOnDevice,
        )

        suspend fun current() = status.observe().first()

        suspend fun fail(code: String, secondsAgo: Long = 0) =
            device.store.recordFailure(device.store.owner(), device.clock.now - secondsAgo.seconds, code)

        suspend fun succeed(ago: kotlin.time.Duration) =
            device.store.recordSuccess(device.store.owner(), device.clock.now - ago)
    }

    @Test
    fun `nothing pending and nothing wrong is synced without attention`() = runTest {
        val setup = Setup()

        val status = setup.current()

        assertEquals(SyncPhase.Synced, status.phase)
        assertEquals(0, status.sendable)
        assertFalse(status.needsAttention)
    }

    @Test
    fun `sendable changes make the state pending and count only what a run can send`() = runTest {
        val setup = Setup()
        setup.device.store.categories.save(category("c1"))
        setup.device.store.categories.save(category("c2"))

        val status = setup.current()

        assertEquals(SyncPhase.Pending, status.phase)
        assertEquals(2, status.sendable)
    }

    @Test
    fun `no internet is offline and keeps the pending count`() = runTest {
        val setup = Setup()
        setup.device.store.categories.save(category("c1"))
        setup.online.value = false

        val status = setup.current()

        assertEquals(SyncPhase.Offline, status.phase)
        assertEquals(1, status.sendable)
        assertFalse(status.needsAttention)
    }

    @Test
    fun `a network failure stored by an earlier run stops being offline when the internet is back`() = runTest {
        val setup = Setup()
        setup.device.store.categories.save(category("c1"))
        setup.fail(SyncNowUseCase.CODE_NETWORK)

        val status = setup.current()

        assertEquals(SyncPhase.Pending, status.phase)
        assertEquals(1, status.sendable)
        assertNull(status.failure)
    }

    @Test
    fun `losing and regaining the internet moves the phase without any run`() = runTest {
        val setup = Setup()
        setup.device.store.categories.save(category("c1"))

        setup.online.value = false
        assertEquals(SyncPhase.Offline, setup.current().phase)
        setup.online.value = true
        assertEquals(SyncPhase.Pending, setup.current().phase)
    }

    @Test
    fun `other failures are failed with their reason and raise the attention`() = runTest {
        val expected = mapOf(
            SyncNowUseCase.CODE_SERVER to SyncFailure.Server,
            SyncNowUseCase.CODE_RATE_LIMITED to SyncFailure.RateLimited,
            SyncNowUseCase.CODE_SESSION to SyncFailure.Session,
            SyncNowUseCase.CODE_INVALID_ITEMS to SyncFailure.InvalidItems,
            "SOMETHING_NEW" to SyncFailure.Server,
        )
        expected.forEach { (code, failure) ->
            val setup = Setup()
            setup.fail(code)

            val status = setup.current()

            assertEquals(SyncPhase.Failed, status.phase)
            assertEquals(failure, status.failure)
            assertTrue(status.needsAttention)
        }
    }

    @Test
    fun `without data on the device a network failure with nothing pending is failed until a success`() = runTest {
        val setup = Setup(keepsDataOnDevice = false)
        setup.fail(SyncNowUseCase.CODE_NETWORK)

        val failed = setup.current()

        assertEquals(SyncPhase.Failed, failed.phase)
        assertEquals(SyncFailure.Network, failed.failure)
        assertTrue(failed.needsAttention)
        setup.succeed(ago = 0.seconds)
        assertEquals(SyncPhase.Synced, setup.current().phase)
    }

    @Test
    fun `without data on the device a network failure with changes pending is failed`() = runTest {
        val setup = Setup(keepsDataOnDevice = false)
        setup.device.store.categories.save(category("c1"))
        setup.fail(SyncNowUseCase.CODE_NETWORK)

        val status = setup.current()

        assertEquals(SyncPhase.Failed, status.phase)
        assertEquals(SyncFailure.Network, status.failure)
        assertEquals(1, status.sendable)
    }

    @Test
    fun `with data on the device a network failure with nothing pending is not an error`() = runTest {
        val setup = Setup()
        setup.fail(SyncNowUseCase.CODE_NETWORK)

        assertEquals(SyncPhase.Synced, setup.current().phase)
    }

    @Test
    fun `an update required answer is its own state with attention and no failure reason`() = runTest {
        val setup = Setup()
        setup.fail(SyncNowUseCase.CODE_UPDATE_REQUIRED)

        val status = setup.current()

        assertEquals(SyncPhase.UpdateRequired, status.phase)
        assertNull(status.failure)
        assertTrue(status.needsAttention)
    }

    @Test
    fun `an unverified e-mail wins over any stored state`() = runTest {
        val setup = Setup(auth = unverifiedUser())
        setup.fail(SyncNowUseCase.CODE_SERVER)

        assertEquals(SyncPhase.EmailNotVerified, setup.current().phase)
    }

    @Test
    fun `pending changes older than a day since the last success raise the attention while offline too`() = runTest {
        val setup = Setup()
        setup.device.store.categories.save(category("c1"))
        setup.succeed(25.hours)
        setup.online.value = false

        val status = setup.current()

        assertEquals(SyncPhase.Offline, status.phase)
        assertTrue(status.needsAttention)
    }

    @Test
    fun `an unconfirmed email with changes to send raises the attention and without them does not`() = runTest {
        val withChanges = Setup(auth = unverifiedUser())
        withChanges.device.store.categories.save(category("c1"))
        val without = Setup(auth = unverifiedUser())

        assertEquals(SyncPhase.EmailNotVerified, withChanges.current().phase)
        assertTrue(withChanges.current().needsAttention)
        assertFalse(without.current().needsAttention)
    }

    @Test
    fun `pending changes with no success yet raise the attention only after a failure or an unconfirmed email`() {
        val now = at(100 * 3_600_000L)

        assertFalse(needsSyncAttention(SyncPhase.Pending, 3, null, now))
        assertFalse(needsSyncAttention(SyncPhase.Offline, 3, null, now))
        assertTrue(needsSyncAttention(SyncPhase.EmailNotVerified, 1, null, now))
        assertFalse(needsSyncAttention(SyncPhase.EmailNotVerified, 0, null, now))
    }

    @Test
    fun `the attention rule needs a failure or sendable changes that waited a whole day`() {
        val now = at(100 * 3_600_000L)
        val twentyFourAgo = now - SYNC_STALE_AFTER
        val almost = now - (SYNC_STALE_AFTER - 1.minutes)

        assertTrue(needsSyncAttention(SyncPhase.Pending, 1, twentyFourAgo, now))
        assertFalse(needsSyncAttention(SyncPhase.Pending, 1, almost, now))
        assertFalse(needsSyncAttention(SyncPhase.Pending, 0, twentyFourAgo, now))
        assertFalse(needsSyncAttention(SyncPhase.Pending, 5, null, now))
        assertFalse(needsSyncAttention(SyncPhase.Synced, 0, now, now))
        assertTrue(needsSyncAttention(SyncPhase.Failed, 0, now, now))
        assertTrue(needsSyncAttention(SyncPhase.UpdateRequired, 0, null, now))
    }
}
