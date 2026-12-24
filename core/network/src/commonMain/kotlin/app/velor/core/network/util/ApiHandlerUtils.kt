package app.velor.core.network.util

import app.velor.core.common.provider.NetworkProvider
import app.velor.core.network.extension.toServerError
import app.velor.core.network.model.ApiError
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
    } catch (ignored: IOException) {
        throw connectionError()
    } catch (error: Exception) {
        if (!networkProvider.internetIsConnected) throw ApiError.Network()
        throw ApiError.Unknown(error)
    }

    private fun connectionError(): ApiError =
        if (networkProvider.internetIsConnected) ApiError.ServerUnreachable() else ApiError.Network()
}
