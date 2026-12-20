package app.velor.core.data.provider

import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class IdGeneratorImplTest {

    private val ids = IdGeneratorImpl()

    @Test
    fun `GIVEN a default category key WHEN deriving its id THEN it is the same name-based UUID on every platform`() {
        assertEquals("35fef8e2-c0f6-56cd-bb22-b8104eaef5cf", ids.categoryId("payments"))
        assertEquals(ids.categoryId("payments"), IdGeneratorImpl().categoryId("payments"))
        assertNotEquals(ids.categoryId("payments"), ids.categoryId("housing"))
    }

    @Test
    fun `GIVEN a series and a month WHEN deriving the occurrence id THEN it is stable and changes with the month`() {
        val june = YearMonth(2026, 6)

        assertEquals("199dc580-691f-53cc-8729-60da356622fb", ids.occurrenceId("series-1", june))
        assertNotEquals(ids.occurrenceId("series-1", june), ids.occurrenceId("series-1", YearMonth(2026, 7)))
        assertNotEquals(ids.occurrenceId("series-1", june), ids.occurrenceId("series-2", june))
    }

    @Test
    fun `GIVEN the generator WHEN creating ids THEN each one is a unique UUIDv7`() {
        val generated = List(50) { ids.newId() }

        assertEquals(generated.size, generated.toSet().size)
        assertTrue(generated.all { it.matches(UUID_V7) })
    }

    private companion object {
        val UUID_V7 = Regex("[0-9a-f]{8}-[0-9a-f]{4}-7[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")
    }
}
