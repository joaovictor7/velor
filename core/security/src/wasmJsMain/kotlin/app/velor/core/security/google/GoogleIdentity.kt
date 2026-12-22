@file:OptIn(ExperimentalWasmJsInterop::class)

package app.velor.core.security.google

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import org.w3c.dom.HTMLElement
import kotlin.coroutines.cancellation.CancellationException
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsString

private const val SCRIPT_URL = "https://accounts.google.com/gsi/client"
private const val LOAD_TIMEOUT_MS = 10_000L

internal object GoogleIdentity {

    private var pending: CompletableDeferred<Boolean>? = null

    val isReady: Boolean get() = gisReady()

    suspend fun load(languageTag: String): Boolean {
        if (gisReady()) return true
        val loading = pending ?: startLoading(languageTag)
        return withTimeoutOrNull(LOAD_TIMEOUT_MS) { loading.await() } ?: false
    }

    fun initialize(clientId: String, hashedNonce: String, onCredential: (String?) -> Unit) =
        gisInitialize(clientId, hashedNonce) { credential -> onCredential(credential?.toString()) }

    fun renderButton(host: HTMLElement, theme: String, width: Int, locale: String) =
        gisRenderButton(host, theme, width, locale)

    fun disableAutoSelect() = gisDisableAutoSelect()

    private fun startLoading(languageTag: String): CompletableDeferred<Boolean> {
        val deferred = CompletableDeferred<Boolean>()
        pending = deferred
        fun finish(ready: Boolean) {
            if (!ready && pending === deferred) pending = null
            deferred.complete(ready)
        }
        try {
            appendScript("$SCRIPT_URL?hl=$languageTag", { finish(gisReady()) }, { finish(false) })
        } catch (error: CancellationException) {
            throw error
        } catch (ignored: Throwable) {
            finish(false)
        }
        return deferred
    }
}

private fun gisReady(): Boolean = js("typeof google !== 'undefined' && !!google.accounts && !!google.accounts.id")

private fun appendScript(src: String, onLoad: () -> Unit, onError: () -> Unit) {
    js(
        """
        const script = document.createElement('script');
        script.src = src;
        script.async = true;
        script.defer = true;
        script.onload = () => onLoad();
        script.onerror = () => { script.remove(); onError(); };
        document.head.appendChild(script);
        """
    )
}

private fun gisInitialize(clientId: String, nonce: String, callback: (JsString?) -> Unit) {
    js(
        """
        google.accounts.id.initialize({
            client_id: clientId,
            nonce: nonce,
            ux_mode: 'popup',
            auto_select: false,
            cancel_on_tap_outside: true,
            callback: (response) => callback(response && response.credential ? response.credential : null)
        });
        """
    )
}

private fun gisRenderButton(host: HTMLElement, theme: String, width: Int, locale: String) {
    js(
        """
        host.innerHTML = '';
        google.accounts.id.renderButton(host, {
            type: 'standard',
            theme: theme,
            size: 'large',
            text: 'continue_with',
            shape: 'pill',
            logo_alignment: 'left',
            width: width,
            locale: locale
        });
        """
    )
}

private fun gisDisableAutoSelect() {
    js(
        """
        try {
            if (typeof google !== 'undefined' && google.accounts && google.accounts.id) {
                google.accounts.id.disableAutoSelect();
            }
        } catch (ignored) {
        }
        """
    )
}
