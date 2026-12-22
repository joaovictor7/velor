package app.velor.core.security.google

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.viewinterop.HtmlElementView
import app.velor.core.domain.model.auth.GoogleCredentialResult
import app.velor.core.domain.model.auth.GoogleNonce
import kotlinx.browser.document
import org.koin.compose.koinInject
import org.w3c.dom.HTMLElement

actual val googleOfficialButtonSupported: Boolean = true

@Composable
actual fun GoogleOfficialButton(
    nonce: GoogleNonce,
    dark: Boolean,
    visible: Boolean,
    onResult: (GoogleCredentialResult) -> Unit,
    modifier: Modifier,
    fallback: @Composable (GoogleButtonStatus) -> Unit,
) {
    val clientId = koinInject<WebGoogleConfig>().clientId
    val languageTag = remember { Locale.current.toLanguageTag() }
    var ready by remember { mutableStateOf<Boolean?>(null) }
    var availableWidth by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current.density
    val session = remember { GoogleButtonSession() }
    SideEffect { session.onResult = onResult }
    DisposableEffect(Unit) { onDispose { session.release() } }
    LaunchedEffect(clientId) {
        ready = clientId != null && GoogleIdentity.load(languageTag)
    }
    Box(modifier = modifier.fillMaxWidth().onSizeChanged { availableWidth = it.width / density }) {
        when (ready) {
            null -> fallback(GoogleButtonStatus.Loading)
            false -> fallback(GoogleButtonStatus.Unavailable)
            true -> if (visible && clientId != null && availableWidth > 0f) {
                HtmlElementView(
                    factory = ::createButtonHost,
                    modifier = Modifier.fillMaxSize(),
                    update = { host ->
                        session.sync(
                            host = host,
                            clientId = clientId,
                            nonce = nonce,
                            look = GoogleButtonLook(
                                theme = googleButtonTheme(dark),
                                width = googleButtonWidth(availableWidth),
                                locale = googleButtonLocale(languageTag),
                            ),
                            onFailure = { ready = false },
                        )
                    },
                )
            }
        }
    }
}

private data class GoogleButtonLook(val theme: String, val width: Int, val locale: String)

private class GoogleButtonSession {
    var onResult: (GoogleCredentialResult) -> Unit = {}
    private var released = false
    private var armedNonce: GoogleNonce? = null
    private var renderedHost: Any? = null
    private var renderedLook: GoogleButtonLook? = null

    fun release() {
        released = true
        renderedHost = null
    }

    fun sync(host: HTMLElement, clientId: String, nonce: GoogleNonce, look: GoogleButtonLook, onFailure: () -> Unit) {
        if (released) return
        try {
            if (armedNonce !== nonce) {
                GoogleIdentity.initialize(clientId, nonce.hashed) { credential ->
                    if (!released) onResult(googleCredentialResult(credential, nonce))
                }
                armedNonce = nonce
                renderedLook = null
            }
            val target = host.firstElementChild as? HTMLElement ?: return
            if (renderedLook != look || renderedHost !== host) {
                GoogleIdentity.renderButton(target, look.theme, look.width, look.locale)
                renderedLook = look
                renderedHost = host
            }
        } catch (ignored: Throwable) {
            onFailure()
        }
    }
}

private fun createButtonHost(): HTMLElement {
    val host = document.createElement("div") as HTMLElement
    val inner = document.createElement("div") as HTMLElement
    inner.style.setProperty("display", "flex")
    inner.style.setProperty("align-items", "center")
    inner.style.setProperty("justify-content", "center")
    inner.style.setProperty("width", "100%")
    inner.style.setProperty("height", "100%")
    host.appendChild(inner)
    return host
}
