package app.velor.core.data.provider

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class FinanceClockImplTest {

    private val first = Instant.parse("2026-12-18T12:00:00Z")
    private val second = Instant.parse("2026-12-20T12:00:00Z")

    private fun Instant.date() = toLocalDateTime(TimeZone.currentSystemDefault()).date

    private class MovableClock(var instant: Instant) : FinanceClockImpl() {
        override fun now() = instant
    }

    @Test
    fun `GIVEN the date moved while asleep WHEN the app resumes THEN the new date is emitted at once`() = runTest {
        val clock = MovableClock(first)
        val dates = mutableListOf<LocalDate>()
        backgroundScope.launch { clock.observeToday().collect { dates += it } }
        runCurrent()

        clock.instant = second
        clock.recheckToday()
        runCurrent()

        assertEquals(listOf(first.date(), second.date()), dates)
    }

    @Test
    fun `GIVEN the same date WHEN the app resumes THEN nothing new is emitted`() = runTest {
        val clock = MovableClock(first)
        val dates = mutableListOf<LocalDate>()
        backgroundScope.launch { clock.observeToday().collect { dates += it } }
        runCurrent()

        clock.recheckToday()
        runCurrent()

        assertEquals(listOf(first.date()), dates)
    }
}
