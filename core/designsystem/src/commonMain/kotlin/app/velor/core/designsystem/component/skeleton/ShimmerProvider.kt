package app.velor.core.designsystem.component.skeleton

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import app.velor.core.designsystem.composition.LocalShimmer

private const val SHIMMER_DURATION_MS = 1300
private val shimmerEasing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

@Immutable
internal class ShimmerState(val progress: State<Float>?)

/**
 * Shares a single sweep animation among every skeleton block below it, so they shine in phase.
 * A provider nested inside another one reuses the outer animation.
 *
 * Pass `animate = false` to honor reduced motion: Compose Multiplatform has no common API to read
 * that system setting, so the caller decides.
 */
@Composable
fun ShimmerProvider(
    animate: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (LocalShimmer.current != null) {
        content()
    } else {
        val progress = if (animate) rememberShimmerProgress() else null
        val state = remember(progress) { ShimmerState(progress) }
        CompositionLocalProvider(LocalShimmer provides state, content = content)
    }
}

@Composable
internal fun rememberShimmerProgress(): State<Float> =
    rememberInfiniteTransition(label = "Shimmer").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = SHIMMER_DURATION_MS, easing = shimmerEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ShimmerProgress",
    )
