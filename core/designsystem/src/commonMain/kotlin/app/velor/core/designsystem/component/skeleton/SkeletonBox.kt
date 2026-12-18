package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.skeleton.enums.SkeletonTone
import app.velor.core.designsystem.theme.VelorTheme

private val defaultLineHeight = VelorTheme.spacing.sm

@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    width: Dp = Dp.Unspecified,
    height: Dp,
    shape: Shape = skeletonShape,
    tone: SkeletonTone = SkeletonTone.Surface,
) {
    val widthModifier = if (width == Dp.Unspecified) Modifier.fillMaxWidth() else Modifier.width(width)
    Spacer(
        modifier = modifier
            .then(widthModifier)
            .height(height)
            .shimmer(tone = tone, shape = shape),
    )
}

@Composable
fun SkeletonLine(
    modifier: Modifier = Modifier,
    height: Dp = defaultLineHeight,
    widthFraction: Float = 1f,
    shape: Shape = skeletonShape,
    tone: SkeletonTone = SkeletonTone.Surface,
) {
    Spacer(
        modifier = modifier
            .fillMaxWidth(widthFraction)
            .height(height)
            .shimmer(tone = tone, shape = shape),
    )
}

@Composable
fun SkeletonCircle(
    modifier: Modifier = Modifier,
    size: Dp,
    tone: SkeletonTone = SkeletonTone.Surface,
) {
    Spacer(
        modifier = modifier
            .size(size)
            .shimmer(tone = tone, shape = CircleShape),
    )
}

@Composable
fun SkeletonSquare(
    modifier: Modifier = Modifier,
    size: Dp,
    cornerRadius: Dp = VelorTheme.radius.large,
    tone: SkeletonTone = SkeletonTone.Surface,
) {
    Spacer(
        modifier = modifier
            .size(size)
            .shimmer(tone = tone, shape = RoundedCornerShape(cornerRadius)),
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ShimmerProvider {
            Column(
                modifier = Modifier.padding(VelorTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
            ) {
                SkeletonBox(width = 160.dp, height = 24.dp)
                SkeletonLine(widthFraction = 0.6f)
                SkeletonCircle(size = 36.dp)
                SkeletonSquare(size = 44.dp)
            }
        }
    }
}
