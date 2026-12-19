package app.velor.core.data.database

import app.velor.core.analytic.event.AnalyticEvent
import app.velor.core.analytic.event.ErrorAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class AnalyticUserDatabaseFailureReporterTest {

    private val sent = mutableListOf<ErrorAnalyticEvent>()
    private val sender = object : AnalyticSender {
        override suspend fun sendEvent(event: AnalyticEvent) = Unit

        override suspend fun sendErrorEvent(event: ErrorAnalyticEvent) {
            sent += event
        }
    }

    @Test
    fun `GIVEN a cause with a path in its message WHEN reporting THEN only the exception types are sent`() = runTest {
        val cause = IllegalStateException("/data/user/0/app/databases/velor-abc.db", IllegalArgumentException("user-1"))

        AnalyticUserDatabaseFailureReporter(sender).report(UserDatabaseFailure.UNREADABLE, cause)

        val message = sent.single().error.message.orEmpty()
        assertEquals("unreadable: IllegalStateException caused by IllegalArgumentException", message)
        assertFalse("velor" in message || "user-1" in message)
    }
}
