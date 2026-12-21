package app.velor.core.auth.data.repository

import app.velor.contract.ApiRoutes
import app.velor.contract.account.ChangeEmailRequest
import app.velor.contract.account.ChangePasswordRequest
import app.velor.contract.account.DeleteAccountRequest
import app.velor.contract.account.MeResponse
import app.velor.contract.account.UpdateProfileRequest
import app.velor.contract.auth.AuthSessionResponse
import app.velor.contract.consent.AcceptConsentsRequest
import app.velor.contract.consent.ConsentStatusDto
import app.velor.contract.error.ApiErrorCode
import app.velor.core.auth.data.mapper.mapAuthErrors
import app.velor.core.auth.data.mapper.toDomain
import app.velor.core.auth.data.mapper.toDto
import app.velor.core.auth.data.session.SessionManager
import app.velor.core.domain.model.auth.Account
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.domain.model.consent.ConsentStatus
import app.velor.core.domain.model.consent.ConsentVersion
import app.velor.core.domain.repository.AccountRepository
import app.velor.core.domain.repository.ConsentRepository
import app.velor.core.network.BffClient
import app.velor.core.network.model.ApiError
import app.velor.core.network.util.ApiCallUtils
import app.velor.core.network.util.ApiHandlerUtils
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.time.Clock

internal class AccountRepositoryImpl(
    private val client: BffClient,
    private val apiCallUtils: ApiCallUtils,
    private val apiHandlerUtils: ApiHandlerUtils,
    private val sessionManager: SessionManager,
    private val notices: AccountNoticeRepository,
) : AccountRepository, ConsentRepository {

    override suspend fun syncAccount(): Account = mapAuthErrors {
        val startedAt = Clock.System.now().toEpochMilliseconds()
        val me = request { client.http.get(ApiRoutes.ME).body<MeResponse>() }
        notices.confirmAlive(me.userId, startedAt)
        me.consent?.let { sessionManager.updateConsent(me.userId, it) }
        me.toDomain()
    }

    override suspend fun accept(accepted: List<ConsentVersion>): ConsentStatus = mapAuthErrors {
        val userId = sessionManager.currentUserId()
        val status = try {
            request {
                client.http.post(ApiRoutes.ME_CONSENTS) { setBody(AcceptConsentsRequest(accepted.map { it.toDto() })) }
                    .body<ConsentStatusDto>()
            }
        } catch (error: ApiError.Server) {
            if (error.code == ApiErrorCode.VALIDATION_FAILED) throw AuthError.ConsentVersionMismatch()
            throw error
        }
        sessionManager.updateConsent(userId, status)
        status.toDomain()
    }

    override suspend fun updateDisplayName(displayName: String) = mapAuthErrors {
        val me = request {
            client.http.patch(ApiRoutes.ME) { setBody(UpdateProfileRequest(displayName)) }.body<MeResponse>()
        }
        sessionManager.updateDisplayName(me.displayName)
    }

    override suspend fun changeEmail(newEmail: String, currentPassword: String) = mapAuthErrors {
        request {
            client.http.post(ApiRoutes.ME_EMAIL) { setBody(ChangeEmailRequest(newEmail, currentPassword)) }
            Unit
        }
    }

    override suspend fun changePassword(currentPassword: String, newPassword: String) {
        try {
            mapAuthErrors { replacePassword(currentPassword, newPassword) }
        } catch (error: AuthError.InvalidSession) {
            withContext(NonCancellable) {
                sessionManager.invalidateRejected(sessionManager.currentIdToken())
                if (sessionManager.state.value !is AuthState.SignedIn) notices.markPasswordMaybeChanged()
            }
            throw error
        }
    }

    private suspend fun replacePassword(currentPassword: String, newPassword: String) {
        try {
            sessionManager.replaceSessionAfter {
                request {
                    client.http.post(ApiRoutes.ME_PASSWORD) {
                        setBody(ChangePasswordRequest(currentPassword, newPassword))
                    }.body<AuthSessionResponse>()
                }
            }
            Unit
        } catch (error: ApiError.Server) {
            if (error.code != ApiErrorCode.PASSWORD_CHANGED_SIGN_IN_REQUIRED) throw error
            withContext(NonCancellable) {
                notices.markPasswordChanged()
                sessionManager.invalidate()
            }
            throw AuthError.PasswordChangedSignInRequired()
        }
    }

    override suspend fun deleteAccount(currentPassword: String?) = mapAuthErrors {
        request {
            client.http.post(ApiRoutes.ME_DELETION) { setBody(DeleteAccountRequest(currentPassword)) }
            Unit
        }
    }

    private suspend fun <T> request(call: suspend () -> T): T {
        try {
            return apiHandlerUtils.errorHandler { apiCallUtils.executeApiCall(call) }
        } catch (error: ApiError.Server) {
            if (error.code == ApiErrorCode.ACCOUNT_NOT_FOUND) {
                withContext(NonCancellable) { sessionManager.accountGone(error.sentBearerToken) }
            }
            throw error
        }
    }
}
