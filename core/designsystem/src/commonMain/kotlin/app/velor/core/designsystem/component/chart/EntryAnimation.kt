package app.velor.core.designsystem.component.chart

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import app.velor.core.designsystem.composition.LocalReduceMotion

internal const val COLUMN_START_SCALE = 0.2f
private const val ENTRY_DURATION_MILLIS = 500
private val entryEasing = CubicBezierEasing(0f, 0f, 0.58f, 1f)
private val bottomCenter = TransformOrigin(0.5f, 1f)
private val centerLeft = TransformOrigin(0f, 0.5f)

/**
 * Scale of a chart bar that grows once, when it enters the composition. [animate] is only read at that moment: changing
 * it later neither starts nor cuts the animation. With reduced motion the bar is already at its full size.
 */
@Composable
internal fun rememberEntryScale(
    animate: Boolean,
    startScale: Float = 0f,
    durationMillis: Int = ENTRY_DURATION_MILLIS,
    delayMillis: Int = 0,
): State<Float> {
    val reduceMotion = LocalReduceMotion.current
    val scale = remember { Animatable(if (animate && !reduceMotion) startScale else 1f) }
    LaunchedEffect(Unit) {
        if (scale.value < 1f) scale.animateTo(1f, tween(durationMillis, delayMillis, entryEasing))
    }
    return scale.asState()
}

internal fun Modifier.growUp(scale: State<Float>): Modifier = graphicsLayer {
    scaleY = scale.value
    transformOrigin = bottomCenter
}

internal fun Modifier.growRight(scale: State<Float>): Modifier = graphicsLayer {
    scaleX = scale.value
    transformOrigin = centerLeft
}
