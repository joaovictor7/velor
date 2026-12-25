package app.velor.web

import androidx.compose.ui.window.ComposeViewport
import app.velor.shared.App
import app.velor.shared.initApp
import app.velor.shared.initKoin
import kotlinx.browser.document

fun main() {
    initKoin { }
    initApp()
    ComposeViewport(document.body!!, configure = { fontFallbackUrl = null }) {
        BrowserBackHandler()
        App()
    }
}
