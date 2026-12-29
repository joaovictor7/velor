package app.velor.core.designsystem.component.swipe

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import app.velor.core.designsystem.component.list.ListRow
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalReduceMotion
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_chevron_left
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.theme.VelorTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private val hintWidth = VelorTheme.sizing.tileWidth
private val hintCircleSize = VelorTheme.sizing.controlMd
private val hintIconSize = VelorTheme.sizing.iconMd
private val hintGap = VelorTheme.spacing.xs
private val hintBorderWidth = VelorTheme.stroke.hairline
private val moveThreshold = VelorTheme.sizing.tileWidth + VelorTheme.spacing.xs
private val restDistance = VelorTheme.sizing.tileWidth + VelorTheme.spacing.lg
private val defaultMinEdge = VelorTheme.spacing.lg
private const val EXIT_MILLIS = 140
private const val ENTER_MILLIS = 220
private const val RETURN_MILLIS = 180
private const val CONTENT_WAIT_MILLIS = 600L

@Stable
interface SwipeBetweenScope {
    /** Moves the element along with the finger. */
    fun Modifier.followsSwipe(): Modifier
}

/**
 * Swiping [content] to the right asks for the previous item of a sequence and to the left for the next one. Only the
 * elements with [SwipeBetweenScope.followsSwipe] move; the space they leave shows [previousLabel] or [nextLabel],
 * filled once releasing is enough. The new content comes in when [contentKey] changes, so give it a value that changes
 * together with what is shown. [nextEnabled] is false at the last item: dragging to the left then moves nothing.
 *
 * The labels stay at the sides of this component, halfway down it. Around a [ContentContainer], pass its width as
 * [contentMaxWidth] so that they stay at the sides of its column instead.
 *
 * Only touch counts, never the mouse, and never within [minEdge] of the sides of the window, which belong to back
 * gestures.
 * A child that scrolls sideways keeps its own drag. Nothing here is announced: keep buttons for the same moves.
 */
@Composable
fun SwipeBetween(
    modifier: Modifier = Modifier,
    contentKey: Any?,
    previousLabel: String,
    nextLabel: String,
    enabled: Boolean = true,
    nextEnabled: Boolean = true,
    minEdge: Dp = defaultMinEdge,
    contentMaxWidth: Dp? = null,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    content: @Composable SwipeBetweenScope.() -> Unit,
) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val state = remember { SwipeBetweenState() }
    val currentKey by rememberUpdatedState(contentKey)
    val currentNextEnabled by rememberUpdatedState(nextEnabled)
    val currentOnPrevious by rememberUpdatedState(onPrevious)
    val currentOnNext by rememberUpdatedState(onNext)
    val reduceMotion by rememberUpdatedState(LocalReduceMotion.current)
    val windowWidth by rememberUpdatedState(LocalWindowInfo.current.containerSize.width)
    val gestures = WindowInsets.systemGestures
    val threshold = with(density) { moveThreshold.toPx() }
    val rest = with(density) { restDistance.toPx() }
    val swipeScope = remember(state) { SwipeBetweenScopeImpl(state) }

    fun release(move: SwipeMove?) {
        scope.launch {
            state.settle(
                move = move,
                distance = windowWidth.toFloat(),
                animated = !reduceMotion,
                contentKey = { currentKey },
                onMove = { if (it == SwipeMove.Previous) currentOnPrevious() else currentOnNext() },
            )
        }
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { state.left = it.positionInWindow().x }
            .pointerInput(enabled, threshold, rest, gestures, layoutDirection, minEdge) {
                if (!enabled) return@pointerInput
                val leftEdge = maxOf(gestures.getLeft(this, layoutDirection).toFloat(), minEdge.toPx())
                val rightEdge = maxOf(gestures.getRight(this, layoutDirection).toFloat(), minEdge.toPx())
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val inside = startsAwayFromEdges(state.left + down.position.x, windowWidth, leftEdge, rightEdge)
                    if (state.settling || down.type != PointerType.Touch || !inside) return@awaitEachGesture
                    var drag = 0f
                    val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                        change.consume()
                        drag = overSlop
                    } ?: return@awaitEachGesture
                    var move: SwipeMove? = null
                    try {
                        state.dragTo(allowedDrag(drag, currentNextEnabled), rest)
                        val released = horizontalDrag(start.id) { change ->
                            drag += change.positionChange().x
                            change.consume()
                            val wasReady = swipeMove(state.pulled, threshold) != null
                            state.dragTo(allowedDrag(drag, currentNextEnabled), rest)
                            if (!wasReady && swipeMove(state.pulled, threshold) != null) {
                                haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                            }
                        }
                        if (released) move = swipeMove(state.pulled, threshold)
                    } finally {
                        release(move)
                    }
                }
            },
    ) {
        swipeScope.content()
        if (contentMaxWidth == null) {
            SwipeHints(Modifier.matchParentSize(), previousLabel, nextLabel, threshold) { state.pulled }
        } else {
            ContentContainer(modifier = Modifier.matchParentSize(), maxWidth = contentMaxWidth) {
                SwipeHints(Modifier.fillMaxSize(), previousLabel, nextLabel, threshold) { state.pulled }
            }
        }
    }
}

@Stable
private class SwipeBetweenState {
    var left = 0f

    /** The drag of the finger, zero once it is released. */
    var pulled by mutableFloatStateOf(0f)
        private set
    var offset by mutableFloatStateOf(0f)
        private set
    var settling by mutableStateOf(false)
        private set

    fun dragTo(drag: Float, rest: Float) {
        pulled = drag
        offset = swipeOffset(drag, rest)
    }

    suspend fun settle(
        move: SwipeMove?,
        distance: Float,
        animated: Boolean,
        contentKey: () -> Any?,
        onMove: (SwipeMove) -> Unit,
    ) {
        settling = true
        pulled = 0f
        try {
            if (move == null) {
                slideTo(0f, RETURN_MILLIS, animated)
                return
            }
            val away = if (move == SwipeMove.Previous) distance else -distance
            if (animated) slideTo(away, EXIT_MILLIS, animated = true) else offset = 0f
            val before = contentKey()
            onMove(move)
            withTimeoutOrNull(CONTENT_WAIT_MILLIS) { snapshotFlow(contentKey).first { it != before } }
            if (animated) {
                offset = -away
                slideTo(0f, ENTER_MILLIS, animated = true)
            }
        } finally {
            offset = 0f
            settling = false
        }
    }

    private suspend fun slideTo(target: Float, millis: Int, animated: Boolean) {
        if (animated) {
            animate(initialValue = offset, targetValue = target, animationSpec = tween(millis)) { value, _ ->
                offset = value
            }
        } else {
            offset = target
        }
    }
}

private class SwipeBetweenScopeImpl(private val state: SwipeBetweenState) : SwipeBetweenScope {
    override fun Modifier.followsSwipe(): Modifier = graphicsLayer { translationX = state.offset }
}

@Composable
private fun SwipeHints(
    modifier: Modifier = Modifier,
    previousLabel: String,
    nextLabel: String,
    threshold: Float,
    pulled: () -> Float,
) {
    Box(modifier = modifier) {
        SwipeHint(
            modifier = Modifier.align(Alignment.CenterStart),
            label = previousLabel,
            icon = Res.drawable.ic_chevron_left,
            pulled = pulled,
            threshold = threshold,
        )
        SwipeHint(
            modifier = Modifier.align(Alignment.CenterEnd),
            label = nextLabel,
            icon = Res.drawable.ic_chevron_right,
            pulled = { -pulled() },
            threshold = threshold,
        )
    }
}

@Composable
private fun SwipeHint(
    modifier: Modifier = Modifier,
    label: String,
    icon: DrawableResource,
    pulled: () -> Float,
    threshold: Float,
) {
    val colors = VelorTheme.colors
    val currentPulled by rememberUpdatedState(pulled)
    val visible by remember { derivedStateOf { currentPulled() > 0f } }
    if (!visible) return
    val ready by remember(threshold) { derivedStateOf { currentPulled() >= threshold } }
    Column(
        modifier = modifier
            .width(hintWidth)
            .graphicsLayer { alpha = (currentPulled() / threshold).coerceIn(0f, 1f) }
            .clearAndSetSemantics { },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(hintGap),
    ) {
        Box(
            modifier = Modifier
                .size(hintCircleSize)
                .background(if (ready) colors.primary else Color.Transparent, CircleShape)
                .border(hintBorderWidth, if (ready) colors.primary else colors.line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                modifier = Modifier.size(hintIconSize),
                painter = painterResource(icon),
                contentDescription = null,
                tint = if (ready) colors.onPrimary else colors.muted,
            )
        }
        Text(text = label, variant = TextVariant.Caption, color = colors.ink, maxLines = 1)
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
            SwipeHint(
                label = "Novembro",
                icon = Res.drawable.ic_chevron_left,
                pulled = { 1f },
                threshold = 1f,
            )
            SwipeBetween(
                contentKey = "Dezembro",
                previousLabel = "Novembro",
                nextLabel = "Janeiro",
                onPrevious = { },
                onNext = { },
            ) {
                ListRow(modifier = Modifier.followsSwipe(), title = "Aluguel", subtitle = "Moradia")
            }
        }
    }
}
