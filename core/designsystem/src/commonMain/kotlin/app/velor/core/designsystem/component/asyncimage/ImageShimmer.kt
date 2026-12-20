package app.velor.core.designsystem.component.asyncimage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.skeleton.ShimmerProvider
import app.velor.core.designsystem.component.skeleton.shimmer
import app.velor.core.designsystem.theme.VelorTheme
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

private val shimmerLimit = 5.seconds

/** Shimmer that fills the image slot, whose shape the caller clips; a slow download ends up showing [fallback]. */
@Composable
internal fun ImageShimmer(fallback: @Composable () -> Unit) {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(shimmerLimit)
        slow = true
    }
    if (slow) fallback() else Spacer(modifier = Modifier.fillMaxSize().shimmer(shape = RectangleShape))
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ShimmerProvider {
            Row(
                modifier = Modifier.padding(VelorTheme.spacing.md),
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
            ) {
                SiglaSize.entries.forEach {
                    Box(modifier = Modifier.size(it.size).clip(RoundedCornerShape(it.radius))) {
                        ImageShimmer(fallback = {})
                    }
                }
            }
        }
    }
}
