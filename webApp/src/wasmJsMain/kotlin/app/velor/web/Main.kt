package app.velor.web

import androidx.compose.ui.window.ComposeViewport
import app.velor.shared.App
import app.velor.shared.initApp
import app.velor.shared.initKoin

fun main() {
    initKoin { }
    initApp()
    ComposeViewport(viewportContainerId = "app", configure = { fontFallbackUrl = null }) {
        BrowserBackHandler()
        App()
    }
}
