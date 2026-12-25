package app.velor.core.data.provider

import app.velor.core.common.provider.NetworkProvider
import kotlin.js.ExperimentalWasmJsInterop

internal class NetworkProviderImpl : NetworkProvider {

    override val internetIsConnected get() = navigatorOnLine()

    // navigator.onLine is false in some browsers that have internet (behind a VPN), so it must not block a call.
    override val canTryInternet = true
}

@OptIn(ExperimentalWasmJsInterop::class)
private fun navigatorOnLine(): Boolean = js("navigator.onLine")
