package app.velor.core.data.provider

import app.velor.core.common.provider.NetworkProvider
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Network.nw_path_get_status
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.Network.nw_path_status_satisfied
import platform.darwin.dispatch_queue_create
import kotlin.concurrent.Volatile

@OptIn(ExperimentalForeignApi::class)
internal class NetworkProviderImpl : NetworkProvider {

    @Volatile
    private var connected = true

    private val monitor = nw_path_monitor_create()

    init {
        nw_path_monitor_set_update_handler(monitor) { path ->
            connected = nw_path_get_status(path) == nw_path_status_satisfied
        }
        nw_path_monitor_set_queue(monitor, dispatch_queue_create(MONITOR_QUEUE, null))
        nw_path_monitor_start(monitor)
    }

    override val internetIsConnected get() = connected

    private companion object {
        const val MONITOR_QUEUE = "app.velor.core.data.network.monitor"
    }
}
