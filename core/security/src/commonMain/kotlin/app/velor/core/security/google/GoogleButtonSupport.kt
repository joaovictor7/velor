package app.velor.core.security.google

import app.velor.core.domain.model.auth.GoogleCredentialResult
import app.velor.core.domain.model.auth.GoogleNonce
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.io.encoding.Base64

internal const val GOOGLE_BUTTON_MIN_WIDTH = 200
internal const val GOOGLE_BUTTON_MAX_WIDTH = 400

internal fun googleButtonWidth(availableWidth: Float): Int =
    availableWidth.toInt().coerceIn(GOOGLE_BUTTON_MIN_WIDTH, GOOGLE_BUTTON_MAX_WIDTH)

internal fun googleButtonTheme(dark: Boolean): String = if (dark) "filled_black" else "outline"

internal fun googleButtonLocale(languageTag: String): String = languageTag.replace('-', '_')

internal fun googleIdTokenNonce(idToken: String): String? = try {
    val payload = idToken.split('.').getOrNull(1)
    if (payload == null) {
        null
    } else {
        val json = Base64.UrlSafe.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL).decode(payload).decodeToString()
        Json.parseToJsonElement(json).jsonObject["nonce"]?.jsonPrimitive?.contentOrNull
    }
} catch (ignored: IllegalArgumentException) {
    null
}

internal fun googleCredentialResult(idToken: String?, nonce: GoogleNonce): GoogleCredentialResult =
    if (idToken.isNullOrBlank() || googleIdTokenNonce(idToken) != nonce.hashed) {
        GoogleCredentialResult.Failure(null)
    } else {
        GoogleCredentialResult.Success(idToken, nonce.raw)
    }
