package app.velor.core.data.alert

import app.velor.core.domain.finance.provider.AlertMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class AlarmPlanTest {

    private val now = Instant.parse("2027-01-10T12:00:00Z")
    private val boot = 7

    private fun alert(key: String, offset: Duration, title: String = key) =
        PreparedAlert(key, now + offset, AlertMessage(title, "body"), "Alerts", emptyMap())

    private fun plan(
        upcoming: List<PreparedAlert> = emptyList(),
        due: List<PreparedAlert> = emptyList(),
        stored: Map<String, Int> = emptyMap(),
    ) = alarmPlan(upcoming, due, stored, boot, now)

    private fun AlarmPlan.keys() = armed.map { it.key }

    @Test
    fun `a future alert is armed whether stored or not`() {
        val result = plan(upcoming = listOf(alert("new", 1.hours), alert("known", 2.hours)), stored = mapOf("known" to 6))

        assertEquals(listOf("new", "known"), result.keys())
        assertEquals(emptySet(), result.cancelled)
    }

    @Test
    fun `a passed alert stored in this boot is armed again`() {
        val result = plan(due = listOf(alert("waiting", -1.hours)), stored = mapOf("waiting" to boot))

        assertEquals(listOf("waiting"), result.keys())
        assertEquals(emptySet(), result.cancelled)
    }

    @Test
    fun `a passed alert that is not stored does not come back`() {
        val result = plan(due = listOf(alert("delivered", -1.hours)))

        assertEquals(emptyList(), result.keys())
        assertEquals(emptySet(), result.cancelled)
    }

    @Test
    fun `a passed alert stored in another boot is cancelled instead of armed`() {
        val result = plan(due = listOf(alert("old", -1.hours)), stored = mapOf("old" to boot - 1))

        assertEquals(emptyList(), result.keys())
        assertEquals(setOf("old"), result.cancelled)
    }

    @Test
    fun `a stored key that is in neither list is cancelled`() {
        val result = plan(upcoming = listOf(alert("kept", 1.hours)), stored = mapOf("kept" to boot, "gone" to boot))

        assertEquals(listOf("kept"), result.keys())
        assertEquals(setOf("gone"), result.cancelled)
    }

    @Test
    fun `the upcoming alert prevails over the due one with the same key`() {
        val result = plan(
            upcoming = listOf(alert("same", 1.hours, "upcoming")),
            due = listOf(alert("same", -1.hours, "due")),
            stored = mapOf("same" to boot),
        )

        assertEquals(listOf("upcoming"), result.armed.map { it.message.title })
        assertEquals(emptySet(), result.cancelled)
    }
}
