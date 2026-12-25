package app.velor.core.data.sync

import app.velor.core.data.background.BackgroundTrigger
import app.velor.core.data.background.BackgroundWorkPolicy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours

class SyncBackgroundScheduleTest {

    @Test
    fun `schedules one periodic request every 8 hours that needs network and keeps an existing one`() = runTest {
        val scheduler = RecordingScheduler()

        SyncBackgroundSchedule(scheduler).schedule()

        val request = scheduler.requests.single()
        assertEquals(SYNC_TASK_ID, request.id)
        assertEquals(SYNC_WORKER_KEY, request.workerKey)
        assertEquals(BackgroundTrigger.Periodic(8.hours, initialDelay = 8.hours), request.trigger)
        assertTrue(request.constraints.requiresNetwork)
        assertEquals(BackgroundWorkPolicy.KEEP, request.policy)
    }

    @Test
    fun `cancel removes the same task id`() {
        val scheduler = RecordingScheduler()

        SyncBackgroundSchedule(scheduler).cancel()

        assertEquals(listOf(SYNC_TASK_ID), scheduler.cancelled)
    }
}
