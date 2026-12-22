package app.velor.core.security.google

internal class IosGoogleSignInConfig(val clientId: String, val serverClientId: String) {
    override fun toString() = "IosGoogleSignInConfig"
}

internal fun googleCallbackScheme(clientId: String): String =
    clientId.split('.').reversed().joinToString(".").lowercase()

internal fun resolveGoogleSignInConfig(
    clientId: String?,
    serverClientId: String?,
    urlSchemes: Collection<String>,
): IosGoogleSignInConfig? {
    val client = clientId?.trim().orEmpty()
    val server = serverClientId?.trim().orEmpty()
    if (client.isEmpty() || server.isEmpty()) return null
    val callback = googleCallbackScheme(client)
    if (urlSchemes.none { it.lowercase() == callback }) return null
    return IosGoogleSignInConfig(client, server)
}
