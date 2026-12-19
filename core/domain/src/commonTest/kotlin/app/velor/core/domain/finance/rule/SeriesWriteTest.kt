package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.series
import app.velor.core.domain.finance.transaction
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class SeriesWriteTest {

    private val later = Instant.fromEpochSeconds(1_700_100_000)
    private val before = series()
    private val july = transaction("july", seriesId = "s", occurrenceMonth = YearMonth(2026, 7))

    @Test
    fun `GIVEN a deletion that ended the series WHEN undoing it THEN the transactions return and the old end date is back`() {
        val write = SeriesWrite(
            series = before.copy(endDate = LocalDate(2026, 6, 30)),
            deletedTransactionIds = setOf("july"),
            at = NOW,
        )

        val undo = write.inverse(previousSeries = before, previousTransactions = emptyList(), at = later)

        assertEquals(setOf("july"), undo.restoredTransactionIds)
        assertEquals(null, undo.series?.endDate)
        assertEquals(later, undo.series?.updatedAt)
        assertFalse(undo.deleteSeries || undo.restoreSeries)
    }

    @Test
    fun `GIVEN a deletion of the whole series WHEN undoing it THEN the series is restored`() {
        val write = SeriesWrite(series = before, deleteSeries = true, deletedTransactionIds = setOf("july"), at = NOW)

        val undo = write.inverse(before, emptyList(), later)

        assertTrue(undo.restoreSeries)
        assertFalse(undo.deleteSeries)
        assertEquals(setOf("july"), undo.restoredTransactionIds)
    }

    @Test
    fun `GIVEN a creation and an edit WHEN undoing them THEN new rows are deleted and changed ones get their old content`() {
        val created = SeriesWrite(series = before, upserts = listOf(july), at = NOW)
        val undoCreation = created.inverse(previousSeries = null, previousTransactions = emptyList(), at = later)

        assertTrue(undoCreation.deleteSeries)
        assertEquals(setOf("july"), undoCreation.deletedTransactionIds)
        assertTrue(undoCreation.upserts.isEmpty())

        val edited = SeriesWrite(series = null, upserts = listOf(july.copy(description = "New")), at = NOW)
        val undoEdit = edited.inverse(previousSeries = null, previousTransactions = listOf(july), at = later)

        assertEquals(listOf(""), undoEdit.upserts.map { it.description })
        assertTrue(undoEdit.deletedTransactionIds.isEmpty())
    }
}
