package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.skeleton.enums.SkeletonTone
import app.velor.core.designsystem.composition.LocalShimmer
import app.velor.core.designsystem.theme.VelorTheme

internal val skeletonShape = RoundedCornerShape(7.dp)

/**
 * Paints the skeleton base color and sweeps a highlight across it, in phase with the enclosing
 * [ShimmerProvider]. Without a provider the block animates on its own.
 */
@Composable
fun Modifier.shimmer(
    tone: SkeletonTone = SkeletonTone.Surface,
    shape: Shape = skeletonShape,
): Modifier {
    val colors = VelorTheme.colors
    val base = if (tone == SkeletonTone.OnHero) colors.shimmerBaseOnHero else colors.shimmerBase
    val shine = if (tone == SkeletonTone.OnHero) colors.shimmerHighlightOnHero else colors.shimmerHighlight
    val state = LocalShimmer.current
    val progress = if (state == null) rememberShimmerProgress() else state.progress
    return this
        .clip(shape)
        .background(base)
        .drawWithContent {
            drawContent()
            val value = progress?.value ?: return@drawWithContent
            val startX = size.width * (2f * value - 1f)
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(shine.copy(alpha = 0f), shine, shine.copy(alpha = 0f)),
                    startX = startX,
                    endX = startX + size.width,
                ),
            )
        }
}
