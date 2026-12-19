package app.velor.core.designsystem.extension

import androidx.compose.ui.geometry.Offset
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TouchDismissTrackerTest {

    private val tracker = TouchDismissTracker(touchSlop = 8f)

    @Test
    fun `GIVEN a touch nobody consumed WHEN it ends THEN it dismisses`() {
        tracker.begin(Offset(10f, 10f), consumed = false)
        tracker.move(Offset(12f, 11f), consumed = false, pressedPointers = 1)

        assertTrue(tracker.shouldDismiss())
    }

    @Test
    fun `GIVEN a down already consumed WHEN it ends THEN it does not dismiss`() {
        tracker.begin(Offset(10f, 10f), consumed = true)

        assertFalse(tracker.shouldDismiss())
    }

    @Test
    fun `GIVEN a child consumes the up WHEN it ends THEN it does not dismiss`() {
        tracker.begin(Offset(10f, 10f), consumed = false)
        tracker.move(Offset(10f, 10f), consumed = true, pressedPointers = 0)

        assertFalse(tracker.shouldDismiss())
    }

    @Test
    fun `GIVEN a drag past the slop on empty area WHEN it ends THEN it does not dismiss`() {
        tracker.begin(Offset(10f, 10f), consumed = false)
        tracker.move(Offset(10f, 40f), consumed = false, pressedPointers = 1)

        assertFalse(tracker.shouldDismiss())
    }

    @Test
    fun `GIVEN a second finger WHEN it ends THEN it does not dismiss`() {
        tracker.begin(Offset(10f, 10f), consumed = false)
        tracker.move(Offset(10f, 10f), consumed = false, pressedPointers = 2)

        assertFalse(tracker.shouldDismiss())
    }

    @Test
    fun `GIVEN a user scroll that consumed the drag WHEN it ends THEN it dismisses`() {
        tracker.begin(Offset(10f, 10f), consumed = false)
        tracker.scrolledByUser()
        tracker.move(Offset(10f, 90f), consumed = true, pressedPointers = 1)

        assertTrue(tracker.shouldDismiss())
    }

    @Test
    fun `GIVEN a scroll in a previous gesture WHEN a new gesture begins THEN the scroll is forgotten`() {
        tracker.begin(Offset(10f, 10f), consumed = false)
        tracker.scrolledByUser()
        tracker.begin(Offset(10f, 10f), consumed = true)

        assertFalse(tracker.shouldDismiss())
    }
}
