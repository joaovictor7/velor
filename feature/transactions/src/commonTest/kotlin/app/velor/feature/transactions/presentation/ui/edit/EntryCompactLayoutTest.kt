package app.velor.feature.transactions.presentation.ui.edit

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EntryCompactLayoutTest {

    private val threeButtons = 72.dp
    private val gestures = 48.dp
    private val iphoneBars = 59.dp + 34.dp

    @Test
    fun `GIVEN 360x640 WHEN the font is 1 THEN the compact layout is used with either navigation bar`() {
        assertTrue(entryNeedsCompactLayout(640.dp, threeButtons, 1.0f))
        assertTrue(entryNeedsCompactLayout(640.dp, gestures, 1.0f))
    }

    @Test
    fun `GIVEN 360x640 WHEN the font is 1 point 3 THEN the compact layout is used`() {
        assertTrue(entryNeedsCompactLayout(640.dp, threeButtons, 1.3f))
        assertTrue(entryNeedsCompactLayout(640.dp, gestures, 1.3f))
    }

    @Test
    fun `GIVEN 320x569 WHEN the font is 1 or 1 point 3 THEN the compact layout is used`() {
        assertTrue(entryNeedsCompactLayout(569.dp, threeButtons, 1.0f))
        assertTrue(entryNeedsCompactLayout(569.dp, threeButtons, 1.3f))
    }

    @Test
    fun `GIVEN 640x360 landscape WHEN the font is 1 or 1 point 3 THEN the compact layout is used`() {
        assertTrue(entryNeedsCompactLayout(360.dp, gestures, 1.0f))
        assertTrue(entryNeedsCompactLayout(360.dp, gestures, 1.3f))
    }

    @Test
    fun `GIVEN 393x852 WHEN the font is 1 or 1 point 3 THEN the screen keeps the fixed keypad`() {
        assertFalse(entryNeedsCompactLayout(852.dp, gestures, 1.0f))
        assertFalse(entryNeedsCompactLayout(852.dp, threeButtons, 1.0f))
        assertFalse(entryNeedsCompactLayout(852.dp, gestures, 1.3f))
    }

    @Test
    fun `GIVEN an iPhone 393x852 with its bars WHEN the font is 1 THEN the screen keeps the fixed keypad`() {
        assertFalse(entryNeedsCompactLayout(852.dp, iphoneBars, 1.0f))
    }

    @Test
    fun `GIVEN category names in two lines WHEN the room is 4dp short THEN the compact layout is used`() {
        assertTrue(entryNeedsCompactLayout(684.dp, gestures, 1.0f))
        assertFalse(entryNeedsCompactLayout(688.dp, gestures, 1.0f))
    }

    @Test
    fun `GIVEN a window of 700 WHEN the font grows THEN the larger font needs the compact layout first`() {
        assertFalse(entryNeedsCompactLayout(700.dp, gestures, 1.0f))
        assertTrue(entryNeedsCompactLayout(700.dp, gestures, 1.3f))
    }

    @Test
    fun `GIVEN a font below 1 WHEN deciding THEN it is treated as 1`() {
        assertTrue(entryNeedsCompactLayout(640.dp, gestures, 0.85f))
        assertFalse(entryNeedsCompactLayout(852.dp, gestures, 0.85f))
    }
}
