package app.velor.core.network.util

import app.velor.core.common.provider.NetworkProvider
import app.velor.core.network.extension.toServerError
import app.velor.core.network.model.ApiError
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import kotlinx.io.IOException
import kotlin.coroutines.cancellation.CancellationException

class ApiHandlerUtils(
    private val networkProvider: NetworkProvider
) {
    suspend fun <T> errorHandler(call: suspend () -> T): T = try {
        call()
    } catch (error: CancellationException) {
        throw error
    } catch (error: ApiError) {
        throw error
    } catch (error: ResponseException) {
        throw error.response.toServerError()
    } catch (ignored: HttpRequestTimeoutException) {
        throw ApiError.Network()
    } catch (ignored: ConnectTimeoutException) {
        throw ApiError.Network()
    } catch (ignored: SocketTimeoutException) {
        throw ApiError.Network()
    } catch (ignored: IOException) {
        throw ApiError.Network()
    } catch (error: Exception) {
        if (!networkProvider.internetIsConnected) throw ApiError.Network()
        throw ApiError.Unknown(error)
    }
}
