package app.velor.core.designsystem.component.sheet

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import app.velor.core.designsystem.theme.VelorTheme

private const val ENTER_DURATION_MS = 240
private val slideDistance = VelorTheme.spacing.lg
private val slideEasing = CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)

@Composable
internal fun sideSheetEnter(): EnterTransition {
    val offset = with(LocalDensity.current) { slideDistance.roundToPx() }
    return fadeIn(tween(ENTER_DURATION_MS)) +
        slideInHorizontally(tween(ENTER_DURATION_MS, easing = slideEasing)) { offset }
}
