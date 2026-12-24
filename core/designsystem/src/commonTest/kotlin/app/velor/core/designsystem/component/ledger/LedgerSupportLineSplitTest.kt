package app.velor.core.designsystem.component.ledger

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LedgerSupportLineSplitTest {

    private val repetition = SupportLineSlot(natural = 100, min = 40)
    private val account = SupportLineSlot(natural = 80, min = 40)
    private val category = SupportLineSlot(natural = 120, min = 56)

    @Test
    fun `GIVEN enough width WHEN splitting THEN everything keeps its natural width`() {
        val split = splitSupportLine(400, 8, repetition, listOf(account), category)

        assertFalse(split.compactRepetition)
        assertEquals(listOf(80), split.accounts)
        assertEquals(120, split.category)
    }

    @Test
    fun `GIVEN a small overflow WHEN splitting THEN only the repetition drops its bar`() {
        val split = splitSupportLine(300, 8, repetition, listOf(account), category)

        assertTrue(split.compactRepetition)
        assertEquals(listOf(80), split.accounts)
        assertEquals(120, split.category)
    }

    @Test
    fun `GIVEN a bigger overflow WHEN splitting THEN the account shrinks before the category`() {
        val split = splitSupportLine(230, 8, repetition, listOf(account), category)

        assertTrue(split.compactRepetition)
        assertEquals(listOf(62), split.accounts)
        assertEquals(120, split.category)
    }

    @Test
    fun `GIVEN a large overflow WHEN splitting THEN the category shrinks last`() {
        val split = splitSupportLine(200, 8, repetition, listOf(account), category)

        assertTrue(split.compactRepetition)
        assertEquals(listOf(40), split.accounts)
        assertEquals(112, split.category)
    }

    @Test
    fun `GIVEN almost no width and no repetition WHEN splitting THEN the names keep their minimums`() {
        val split = splitSupportLine(10, 8, null, listOf(account), category)

        assertEquals(listOf(40), split.accounts)
        assertEquals(56, split.category)
    }

    @Test
    fun `GIVEN the minimums do not fit WHEN there is a repetition THEN the names give up more so it stays whole`() {
        val split = splitSupportLine(120, 8, repetition, listOf(account), category)

        assertTrue(split.compactRepetition)
        assertEquals(listOf(16), split.accounts)
        assertEquals(56, split.category)
    }

    @Test
    fun `GIVEN two accounts WHEN they shrink THEN both give up width`() {
        val split = splitSupportLine(250, 8, null, listOf(account, account), category)

        assertEquals(listOf(61, 61), split.accounts)
        assertEquals(120, split.category)
    }

    @Test
    fun `GIVEN no category and no repetition WHEN splitting THEN it still fits the accounts`() {
        val split = splitSupportLine(1000, 0, null, listOf(account), null)

        assertFalse(split.compactRepetition)
        assertEquals(listOf(80), split.accounts)
        assertEquals(0, split.category)
    }
}
