package app.velor.core.data.alert

import app.velor.core.data.sync.FakeAuth
import app.velor.core.data.sync.verifiedUser
import app.velor.core.domain.finance.model.AlertGroup
import app.velor.core.domain.finance.model.AlertItem
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.domain.finance.provider.AlertMessage
import app.velor.core.domain.finance.provider.AlertMessageComposer
import app.velor.core.domain.model.auth.AuthState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class GuardedAlertSchedulerTest {

    private val auth = FakeAuth(verifiedUser())
    private val gate = CompletableDeferred<Unit>()
    private val armed = mutableListOf<PreparedAlert>()
    private val delivered = mutableListOf<PreparedAlert>()
    private var replacements = 0
    private var composed = 0

    private val scheduler = GuardedAlertScheduler(
        composer = object : AlertMessageComposer {
            override suspend fun channelName() = "Alerts"

            override suspend fun compose(group: AlertGroup): AlertMessage {
                if (composed++ > 0) gate.await()
                return AlertMessage("title", "body")
            }
        },
        auth = auth,
        system = object : SystemAlerts {
            override fun replace(upcoming: List<PreparedAlert>, due: List<PreparedAlert>) {
                replacements++
                armed.clear()
                armed += upcoming
                delivered.clear()
                delivered += due
            }

            override fun cancelAll() {
                armed.clear()
                delivered.clear()
            }
        },
    )

    private fun group(day: Int) = AlertGroup(
        type = AlertType.OVERDUE_PAYMENT,
        day = LocalDate(2027, 1, day),
        notifyAt = Instant.parse("2027-01-0${day}T09:00:00Z"),
        items = listOf(
            AlertItem(
                "a$day",
                AlertType.OVERDUE_PAYMENT,
                "t$day",
                null,
                -1,
                "BRL",
                LocalDate(2027, 1, day),
                null,
                false,
            ),
        ),
        totalCents = -1,
        totalCurrency = "BRL",
    )

    @Test
    fun `an uninterrupted schedule hands over both lists for the signed in user`() = runTest {
        gate.complete(Unit)

        scheduler.schedule(upcoming = listOf(group(2)), due = listOf(group(1)))

        assertEquals(listOf(group(2).alertKey), armed.map { it.key })
        assertEquals(listOf(group(1).alertKey), delivered.map { it.key })
        assertEquals("user-1", armed.single().payload[ALERT_USER_KEY])
        assertEquals("Alerts", armed.single().channelName)

        scheduler.cancelAll()

        assertEquals(0, armed.size + delivered.size)
    }

    @Test
    fun `cancelAll during a suspended schedule is not undone when it resumes`() = runTest {
        val job = launch { scheduler.schedule(listOf(group(1), group(2)), emptyList()) }
        runCurrent()

        auth.state.value = AuthState.SignedOut
        scheduler.cancelAll()
        gate.complete(Unit)
        job.join()

        assertEquals(0, replacements)
        assertEquals(0, armed.size)
    }

    @Test
    fun `a schedule cancelled half way followed by cancelAll leaves nothing`() = runTest {
        val job = launch { scheduler.schedule(listOf(group(1), group(2)), emptyList()) }
        runCurrent()

        job.cancelAndJoin()
        auth.state.value = AuthState.SignedOut
        scheduler.cancelAll()
        gate.complete(Unit)
        runCurrent()

        assertEquals(0, replacements)
        assertEquals(0, armed.size)
    }

    @Test
    fun `a change of user during the schedule drops what was prepared for the previous one`() = runTest {
        val job = launch { scheduler.schedule(listOf(group(1), group(2)), emptyList()) }
        runCurrent()

        auth.state.value = verifiedUser("user-2")
        gate.complete(Unit)
        job.join()

        assertEquals(0, replacements)
    }

    @Test
    fun `without a session nothing is composed or handed over`() = runTest {
        auth.state.value = AuthState.SignedOut
        gate.complete(Unit)

        scheduler.schedule(listOf(group(1)), listOf(group(2)))

        assertEquals(0, composed)
        assertEquals(0, replacements)
    }
}
