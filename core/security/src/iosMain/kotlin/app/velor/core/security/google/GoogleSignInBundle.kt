package app.velor.core.security.google

import platform.Foundation.NSBundle
import platform.Foundation.NSDictionary
import platform.Foundation.dictionaryWithContentsOfFile

private const val FIREBASE_CONFIG_RESOURCE = "GoogleService-Info"
private const val CLIENT_ID_KEY = "CLIENT_ID"
private const val URL_TYPES_KEY = "CFBundleURLTypes"
private const val URL_SCHEMES_KEY = "CFBundleURLSchemes"

internal fun bundledGoogleClientId(): String? {
    val path = NSBundle.mainBundle.pathForResource(FIREBASE_CONFIG_RESOURCE, ofType = "plist") ?: return null
    val values = NSDictionary.dictionaryWithContentsOfFile(path) ?: return null
    return values[CLIENT_ID_KEY] as? String
}

internal fun bundledUrlSchemes(): List<String> {
    val urlTypes = NSBundle.mainBundle.objectForInfoDictionaryKey(URL_TYPES_KEY) as? List<*> ?: return emptyList()
    return urlTypes.flatMap { type ->
        ((type as? Map<*, *>)?.get(URL_SCHEMES_KEY) as? List<*>).orEmpty().filterIsInstance<String>()
    }
}
