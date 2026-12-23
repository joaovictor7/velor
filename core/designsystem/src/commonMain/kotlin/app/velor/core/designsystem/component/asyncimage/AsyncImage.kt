package app.velor.core.designsystem.component.asyncimage

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import app.velor.core.designsystem.util.isPreview
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.LocalPlatformContext
import coil3.compose.SubcomposeAsyncImage
import coil3.network.NetworkFetcher
import coil3.network.ktor3.asNetworkClient
import coil3.request.ImageRequest
import coil3.svg.SvgDecoder
import io.ktor.client.HttpClient

private const val HTTPS_SCHEME = "https://"

internal fun isHttpsImageUrl(url: String?): Boolean = url != null && url.startsWith(HTTPS_SCHEME, ignoreCase = true)

private var loader: ImageLoader? = null

@OptIn(ExperimentalCoilApi::class)
private fun remoteImageLoader(context: PlatformContext): ImageLoader =
    loader ?: ImageLoader.Builder(context)
        .components {
            add(NetworkFetcher.Factory(networkClient = { SizeLimitedNetworkClient(HttpClient().asNetworkClient()) }))
            add(SvgDecoder.Factory())
        }
        .build()
        .also { loader = it }

/**
 * Image downloaded from [url] (PNG or SVG, up to 1 MB), only over https and without credentials. It shimmers while it
 * loads. When the link is missing or not https, when the download fails and when it takes too long, [fallback] is drawn
 * instead; [onLoaded] runs once the image shows.
 */
@Composable
fun AsyncImage(
    modifier: Modifier = Modifier,
    url: String?,
    alignment: Alignment = Alignment.Center,
    contentScale: ContentScale = ContentScale.Fit,
    onLoaded: () -> Unit = {},
    fallback: @Composable () -> Unit,
) {
    if (isPreview || url == null || !isHttpsImageUrl(url)) {
        fallback()
        return
    }
    val context = LocalPlatformContext.current
    SubcomposeAsyncImage(
        model = ImageRequest.Builder(context).data(url).build(),
        imageLoader = remoteImageLoader(context),
        contentDescription = null,
        modifier = modifier,
        alignment = alignment,
        contentScale = contentScale,
        onSuccess = { onLoaded() },
        loading = { ImageShimmer(fallback = fallback) },
        error = { fallback() },
    )
}
