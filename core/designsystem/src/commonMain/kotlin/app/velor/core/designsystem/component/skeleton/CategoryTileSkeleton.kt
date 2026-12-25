package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.theme.VelorTheme

private const val TILE_COUNT = 6
private val nameWidths = listOf(48.dp, 56.dp, 40.dp)

/** The shape of `CategoryTile`; [index] picks one of three name widths. */
@Composable
fun CategoryTileSkeleton(
    modifier: Modifier = Modifier,
    index: Int = 0,
) {
    Column(
        modifier = modifier.width(VelorTheme.sizing.tileWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        SkeletonSquare(size = VelorTheme.sizing.controlMd)
        SkeletonBox(width = nameWidths[index.mod(nameWidths.size)], height = VelorTheme.spacing.sm)
    }
}

/** The shape of `CategoryTileRow`: a strip that goes past the edge of the screen and does not scroll. */
@Composable
fun CategoryTileRowSkeleton(modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth().horizontalScroll(state = rememberScrollState(), enabled = false)) {
        repeat(TILE_COUNT) { CategoryTileSkeleton(index = it) }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ShimmerProvider {
            Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
                CategoryTileRowSkeleton()
            }
        }
    }
}
