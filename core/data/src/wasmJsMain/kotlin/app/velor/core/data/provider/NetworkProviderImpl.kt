package app.velor.core.data.provider

import app.velor.core.common.provider.NetworkProvider
import kotlin.js.ExperimentalWasmJsInterop

internal class NetworkProviderImpl : NetworkProvider {

    override val internetIsConnected get() = navigatorOnLine()
}

@OptIn(ExperimentalWasmJsInterop::class)
private fun navigatorOnLine(): Boolean = js("navigator.onLine")
