package app.velor.core.designsystem.component.asyncimage

import androidx.compose.foundation.Image
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_refresh
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.isPreview
import coil3.compose.LocalPlatformContext
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import coil3.request.ImageRequest
import coil3.request.crossfade
import org.jetbrains.compose.resources.painterResource

@Composable
fun AsyncImage(
    modifier: Modifier = Modifier,
    loadingModifier: Modifier = Modifier,
    url: String,
    alignment: Alignment = Alignment.Center,
    contentScale: ContentScale = ContentScale.None
) {
    if (isPreview) {
        PlaceholderImage(modifier = modifier, contentScale = contentScale)
        return
    }
    SubcomposeAsyncImage(
        model = ImageRequest.Builder(LocalPlatformContext.current)
            .data(url)
            .crossfade(true)
            .build(),
        contentDescription = null,
        alignment = alignment,
        loading = {
            CircularProgressIndicator(modifier = loadingModifier)
        },
        success = {
            SubcomposeAsyncImageContent(
                modifier = modifier,
                contentScale = contentScale
            )
        },
    )
}

@Composable
private fun PlaceholderImage(modifier: Modifier, contentScale: ContentScale) {
    Image(
        modifier = modifier,
        painter = painterResource(Res.drawable.ic_refresh),
        contentDescription = null,
        colorFilter = ColorFilter.tint(LocalContentColor.current),
        contentScale = contentScale,
    )
}

@Composable
@Preview
private fun Preview() {
    VelorTheme {
        AsyncImage(url = "https://url-fake.com")
    }
}