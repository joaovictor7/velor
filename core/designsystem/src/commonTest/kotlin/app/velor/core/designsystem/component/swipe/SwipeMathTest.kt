package app.velor.core.designsystem.component.swipe

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SwipeMathTest {

    @Test
    fun theContentFollowsTheFingerAndThenResists() {
        assertEquals(60f, swipeOffset(drag = 60f, rest = 100f))
        assertEquals(-100f, swipeOffset(drag = -100f, rest = 100f))
        assertEquals(120f, swipeOffset(drag = 200f, rest = 100f), absoluteTolerance = 0.01f)
        assertEquals(-120f, swipeOffset(drag = -200f, rest = 100f), absoluteTolerance = 0.01f)
    }

    @Test
    fun draggingRightGoesBackAndLeftGoesForwardOnlyPastTheThreshold() {
        assertNull(swipeMove(drag = 87f, threshold = 88f))
        assertNull(swipeMove(drag = -87f, threshold = 88f))
        assertEquals(SwipeMove.Previous, swipeMove(drag = 88f, threshold = 88f))
        assertEquals(SwipeMove.Next, swipeMove(drag = -88f, threshold = 88f))
    }

    @Test
    fun withoutANextItemOnlyDraggingRightCounts() {
        assertEquals(0f, allowedDrag(drag = -200f, nextEnabled = false))
        assertEquals(200f, allowedDrag(drag = 200f, nextEnabled = false))
        assertEquals(-200f, allowedDrag(drag = -200f, nextEnabled = true))
    }

    @Test
    fun theSidesOfTheWindowBelongToTheSystem() {
        assertFalse(startsAwayFromEdges(x = 10f, windowWidth = 400, leftEdge = 24f, rightEdge = 24f))
        assertFalse(startsAwayFromEdges(x = 390f, windowWidth = 400, leftEdge = 24f, rightEdge = 24f))
        assertTrue(startsAwayFromEdges(x = 200f, windowWidth = 400, leftEdge = 24f, rightEdge = 24f))
    }
}
