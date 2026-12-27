package app.velor.core.security.google

import android.annotation.SuppressLint
import android.content.Context

private const val WEB_CLIENT_ID_RESOURCE = "default_web_client_id"

// The resource only exists when google-services.json is present, so R cannot reference it.
@SuppressLint("DiscouragedApi")
internal fun Context.googleWebClientId(): String? {
    val id = resources.getIdentifier(WEB_CLIENT_ID_RESOURCE, "string", packageName)
    return if (id == 0) null else getString(id).takeIf { it.isNotBlank() }
}
