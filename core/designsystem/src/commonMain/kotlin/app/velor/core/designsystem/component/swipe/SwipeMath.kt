package app.velor.core.designsystem.component.swipe

import kotlin.math.abs
import kotlin.math.sign

private const val PAST_REST_RATIO = 0.2f

internal enum class SwipeMove { Previous, Next }

/** How far the content goes for a [drag] of the finger: along with it up to [rest], and much less after that. */
internal fun swipeOffset(drag: Float, rest: Float): Float {
    val distance = abs(drag)
    return if (distance <= rest) drag else sign(drag) * (rest + (distance - rest) * PAST_REST_RATIO)
}

/** The [drag] that counts: without a next item, dragging to the left is the same as not dragging. */
internal fun allowedDrag(drag: Float, nextEnabled: Boolean): Float = if (nextEnabled) drag else drag.coerceAtLeast(0f)

/** The move a [drag] makes when released, or null while it is shorter than [threshold]. */
internal fun swipeMove(drag: Float, threshold: Float): SwipeMove? = when {
    drag >= threshold -> SwipeMove.Previous
    drag <= -threshold -> SwipeMove.Next
    else -> null
}

/** Whether a touch at [x] of the window is away from the sides, where the system has its own gesture. */
internal fun startsAwayFromEdges(x: Float, windowWidth: Int, leftEdge: Float, rightEdge: Float): Boolean =
    x >= leftEdge && x <= windowWidth - rightEdge
