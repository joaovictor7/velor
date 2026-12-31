@file:OptIn(ExperimentalWasmJsInterop::class, InternalComposeUiApi::class)

package app.velor.web

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.LocalPlatformScreenReader
import androidx.compose.ui.platform.PlatformScreenReader
import androidx.compose.ui.window.ComposeViewport
import app.velor.shared.App
import app.velor.shared.initApp
import app.velor.shared.initKoin
import kotlin.js.ExperimentalWasmJsInterop

fun main() {
    initKoin { }
    initApp()
    ComposeViewport(viewportContainerId = "app", configure = { fontFallbackUrl = null }) {
        LaunchedEffect(Unit) { focusCanvas() }
        BrowserBackHandler()
        CompositionLocalProvider(LocalPlatformScreenReader provides NoExtraListItems) {
            App(onReady = ::removeLoading)
        }
    }
}

private object NoExtraListItems : PlatformScreenReader {
    override val isActive = false
}

// Compose paints an empty canvas white, so the page loading covers it until the first screen has been drawn.
private fun removeLoading(): Unit =
    js(
        """{
            requestAnimationFrame(() => requestAnimationFrame(() => document.getElementById('loading')?.remove()));
        }""",
    )

// Without the DOM focus on the canvas the browser sends no key to Compose until the first click.
private fun focusCanvas(): Unit =
    js(
        """{
            if (document.activeElement === document.body) {
                document.getElementById('app')?.firstElementChild?.firstElementChild?.shadowRoot
                    ?.querySelector('canvas')?.focus();
            }
        }""",
    )
