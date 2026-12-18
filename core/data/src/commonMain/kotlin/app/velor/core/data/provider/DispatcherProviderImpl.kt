package app.velor.core.data.provider

import app.velor.core.common.provider.DispatcherProvider
import kotlinx.coroutines.Dispatchers

internal class DispatcherProviderImpl : DispatcherProvider {
    override val io = ioDispatcher
    override val main = Dispatchers.Main
    override val default = Dispatchers.Default
}
