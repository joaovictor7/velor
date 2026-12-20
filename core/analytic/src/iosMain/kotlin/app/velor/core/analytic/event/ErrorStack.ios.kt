package app.velor.core.analytic.event

import kotlin.experimental.ExperimentalNativeApi

private const val MAX_FRAMES = 50

@OptIn(ExperimentalNativeApi::class)
internal actual fun Throwable.copyStackTo(target: SanitizedException) {
    target.frames = getStackTrace().take(MAX_FRAMES)
}
