package app.velor.core.data.alert

import app.velor.core.domain.finance.model.AlertGroup
import app.velor.core.domain.finance.model.AlertItem
import app.velor.core.domain.finance.model.AlertTap
import app.velor.core.domain.finance.model.AlertType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

class AlertTapPayloadTest {

    private val day = LocalDate(2026, 6, 10)

    private fun item(targetId: String) = AlertItem(
        alertId = "alert-$targetId",
        type = AlertType.EXPECTED_INCOME,
        targetId = targetId,
        name = "Rent",
        amountCents = 100,
        currency = "BRL",
        referenceDate = day,
        statementMonth = null,
        settled = false,
    )

    private val group = AlertGroup(
        type = AlertType.EXPECTED_INCOME,
        day = day,
        notifyAt = Instant.fromEpochMilliseconds(0),
        items = listOf(item("t1"), item("t2@2026-06")),
        totalCents = 200,
        totalCurrency = "BRL",
    )

    private val payload = group.tapPayload("user-1")

    @Test
    fun `the payload of a group is read back as the tap on it`() {
        assertEquals(
            AlertTap("user-1", AlertType.EXPECTED_INCOME, day, listOf("t1", "t2@2026-06")),
            alertTapOf(payload::get),
        )
        assertEquals("EXPECTED_INCOME:2026-06-10", group.alertKey)
    }

    @Test
    fun `the payload carries no name and no value`() {
        assertEquals(setOf(ALERT_USER_KEY, ALERT_TYPE_KEY, ALERT_DAY_KEY, ALERT_TARGETS_KEY), payload.keys)
    }

    @Test
    fun `a payload with any field missing is not a tap`() {
        payload.keys.forEach { missing ->
            assertNull(alertTapOf((payload - missing)::get), missing)
        }
        assertNull(alertTapOf { null })
    }

    @Test
    fun `a payload with an invalid field is not a tap`() {
        listOf(
            ALERT_TYPE_KEY to "UNKNOWN",
            ALERT_DAY_KEY to "tomorrow",
            ALERT_DAY_KEY to "",
            ALERT_DAY_KEY to "2026-02-30",
            ALERT_TARGETS_KEY to "",
            ALERT_TARGETS_KEY to " , ",
        ).forEach { (key, value) ->
            assertNull(alertTapOf((payload + (key to value))::get), "$key=$value")
        }
    }
}
