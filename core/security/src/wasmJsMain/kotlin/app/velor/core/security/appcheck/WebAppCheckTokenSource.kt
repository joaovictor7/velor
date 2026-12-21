@file:OptIn(ExperimentalWasmJsInterop::class)

package app.velor.core.security.appcheck

import app.velor.core.domain.enums.Flavor
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.app
import dev.gitlive.firebase.js
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.await
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.js

internal data class WebAttestation(val siteKey: String?, val debug: Boolean)

internal fun webAttestation(flavor: Flavor, siteKey: String?): WebAttestation? {
    val key = siteKey?.takeIf { it.isNotBlank() }
    return when (flavor) {
        Flavor.DEVELOP -> WebAttestation(siteKey = key, debug = true)
        Flavor.PRODUCTION -> key?.let { WebAttestation(siteKey = it, debug = false) }
    }
}

internal class WebAppCheckTokenSource(private val attestation: WebAttestation) : AppCheckTokenSource {

    private val appCheck by lazy {
        if (attestation.debug) enableDebugToken()
        val provider = attestation.siteKey?.let { ReCaptchaEnterpriseProvider(it) }
            ?: CustomProvider(debugOnlyProviderOptions())
        initializeAppCheck(Firebase.app.js, appCheckOptions(provider))
    }

    override suspend fun getToken(forceRefresh: Boolean): String {
        val token = try {
            tokenOf(requestAppCheckToken(appCheck, forceRefresh).await<JsAny?>())
        } catch (error: CancellationException) {
            throw error
        } catch (ignored: Throwable) {
            null
        }
        return token?.takeIf { it.isNotBlank() } ?: throw WebAppCheckTokenException()
    }
}

internal class WebAppCheckTokenException : Exception("App Check token unavailable")

private fun enableDebugToken() {
    js("self.FIREBASE_APPCHECK_DEBUG_TOKEN = true;")
}

private fun debugOnlyProviderOptions(): JsAny =
    js("({ getToken: () => Promise.reject(new Error('debug provider only')) })")

// Auto refresh would spend reCAPTCHA assessments while no request needs a token.
private fun appCheckOptions(provider: JsAny): JsAny =
    js("({ provider: provider, isTokenAutoRefreshEnabled: false })")

private fun tokenOf(result: JsAny?): String? = js("result && result.token ? result.token : null")
