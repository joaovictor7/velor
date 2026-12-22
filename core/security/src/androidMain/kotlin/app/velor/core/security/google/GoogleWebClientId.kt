package app.velor.core.security.google

import android.content.Context

private const val WEB_CLIENT_ID_RESOURCE = "default_web_client_id"

internal fun Context.googleWebClientId(): String? {
    val id = resources.getIdentifier(WEB_CLIENT_ID_RESOURCE, "string", packageName)
    return if (id == 0) null else getString(id).takeIf { it.isNotBlank() }
}
