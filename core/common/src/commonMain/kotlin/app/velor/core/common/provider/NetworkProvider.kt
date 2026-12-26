package app.velor.core.common.provider

interface NetworkProvider {
    val internetIsConnected: Boolean

    /**
     * False only when a call is sure to fail, so it is not worth trying. Gates actions; [internetIsConnected] is
     * the hint that explains a call that already failed.
     */
    val canTryInternet: Boolean get() = internetIsConnected
}