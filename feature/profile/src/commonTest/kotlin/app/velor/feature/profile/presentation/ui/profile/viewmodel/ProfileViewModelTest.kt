package app.velor.feature.profile.presentation.ui.profile.viewmodel

import app.cash.turbine.test
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.DeleteUserAccountUseCase
import app.velor.core.auth.usecase.SendPasswordResetUseCase
import app.velor.core.domain.model.auth.Account
import app.velor.core.domain.model.auth.AccountNotices
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthProvider
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.model.auth.PendingEmailChange
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.domain.repository.AccountRepository
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.UserDataEraser
import app.velor.core.router.navkey.settings.ExportDataNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.testing.messaging.RecordingMessenger
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.profile.analytic.screen.ProfileScreenAnalytic
import app.velor.feature.profile.presentation.message.ProfileMessage
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProfileViewModelTest : BaseTest() {

    private val events = mutableListOf<String>()
    private var gate: CompletableDeferred<Unit>? = null
    private var failure: Throwable? = null
    private var storedNotices = AccountNotices()
    private val messenger = RecordingMessenger<ProfileMessage>()

    private val passwordUser = AuthUser("user-1", "ana@email.com", "Ana", true, listOf(AuthProvider.PASSWORD))
    private val socialUser = AuthUser("user-2", "bia@email.com", "Bia", true, listOf(AuthProvider.GOOGLE))

    private val auth = object : AuthRepository {
        override val authState = MutableStateFlow<AuthState>(AuthState.SignedIn(passwordUser))
        override suspend fun signIn(email: String, password: String) = Unit
        override suspend fun signInWithGoogle(idToken: String, nonce: String) = Unit
        override suspend fun signUp(displayName: String, email: String, password: String) = Unit
        override suspend fun resendVerification() = Unit
        override suspend fun refreshEmailVerified() = true
        override suspend fun sendPasswordReset(email: String) {
            events += "reset:$email"
            failure?.let { throw it }
        }

        override suspend fun signOut() = Unit
        override suspend fun invalidateSession() {
            events += "invalidate"
        }
    }

    private val accounts = object : AccountRepository {
        override suspend fun syncAccount(): Account = error("unused")
        override suspend fun updateDisplayName(displayName: String) = record("name:$displayName")
        override suspend fun changeEmail(newEmail: String, currentPassword: String) = record("email:$newEmail")
        override suspend fun changePassword(currentPassword: String, newPassword: String) = record("password")
        override suspend fun deleteAccount(currentPassword: String?) = record("delete:${currentPassword ?: "none"}")

        private suspend fun record(entry: String) {
            events += entry
            gate?.await()
            failure?.let { throw it }
        }
    }

    private val notices = object : AccountNoticeRepository {
        override suspend fun get() = storedNotices
        override suspend fun savePendingEmailChange(change: PendingEmailChange) {
            storedNotices = storedNotices.copy(pendingEmailChange = change)
        }

        override suspend fun clearPendingEmailChange() {
            storedNotices = storedNotices.copy(pendingEmailChange = null)
        }

        override suspend fun markPasswordChanged() = Unit
        override suspend fun clearPasswordChanged() = Unit
        override suspend fun markAccountGone() = Unit
        override suspend fun clearAccountGone() = Unit
        override suspend fun markPasswordMaybeChanged() = Unit
        override suspend fun clearForUser(userId: String) {
            events += "notices"
        }

        override suspend fun markDeletionInFlight(userId: String) = Unit
        override suspend fun markDeletionUncertain(userId: String) = Unit
        override suspend fun markDeletionConfirmed(userId: String) = Unit
        override suspend fun clearDeletion(userId: String) = Unit
        override suspend fun saveUnsentChanges(count: Int) = Unit
        override suspend fun completeDeletion(userId: String) = Unit
        override suspend fun confirmAlive(userId: String, startedAtMillis: Long) = Unit
        override suspend fun settleInFlightDeletion() = Unit
    }

    private val eraser = object : UserDataEraser {
        override suspend fun erase(userId: String) {
            events += "erase:$userId"
        }
    }

    private fun viewModel(
        user: AuthUser = passwordUser,
        exportAvailable: Boolean = true,
        dataOnDevice: Boolean = true,
    ): ProfileViewModel {
        auth.authState.value = AuthState.SignedIn(user)
        val analytic = mock<AnalyticSender>(MockMode.autoUnit)
        return ProfileViewModel(
            analyticSender = analytic,
            authRepository = auth,
            accounts = accounts,
            notices = notices,
            sendPasswordReset = SendPasswordResetUseCase(auth),
            deleteUserAccount = DeleteUserAccountUseCase(accounts, auth, eraser, notices),
            messenger = messenger,
            exportAvailable = exportAvailable,
            asyncTaskUtils = AsyncTaskUtils(analytic, ProfileScreenAnalytic),
            dataOnDevice = dataOnDevice,
        )
    }

    @Test
    fun `GIVEN a signed in user WHEN created THEN the state shows name and e-mail and the pending change`() {
        storedNotices = AccountNotices(pendingEmailChange = PendingEmailChange("user-1", "novo@email.com"))

        val state = viewModel().uiState.value

        assertEquals("Ana", state.displayName)
        assertEquals("ana@email.com", state.email)
        assertTrue(state.hasPassword)
        assertEquals("novo@email.com", state.pendingEmail)
    }

    @Test
    fun `GIVEN data kept only in memory WHEN created THEN the state says it is not on the device`() {
        assertFalse(viewModel(dataOnDevice = false).uiState.value.dataOnDevice)
    }

    @Test
    fun `GIVEN a pending change of another user WHEN created THEN it is not shown`() {
        storedNotices = AccountNotices(pendingEmailChange = PendingEmailChange("user-9", "novo@email.com"))

        assertNull(viewModel().uiState.value.pendingEmail)
    }

    @Test
    fun `GIVEN a valid name WHEN saving twice at once THEN the server is called once and the sheet closes`() {
        val viewModel = viewModel()
        gate = CompletableDeferred()
        viewModel.openSheet(ProfileSheet.Name)

        viewModel.saveName("  Ana Lima ")
        viewModel.saveName("Ana Lima")
        gate?.complete(Unit)

        assertEquals(listOf("name:Ana Lima"), events)
        assertNull(viewModel.uiState.value.sheet)
        assertEquals(listOf(ProfileMessage.NameChanged), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN a short name WHEN saving THEN an error shows and nothing is sent`() {
        val viewModel = viewModel()
        viewModel.openSheet(ProfileSheet.Name)

        viewModel.saveName(" A ")

        assertEquals(ProfileError.InvalidName, viewModel.uiState.value.error)
        assertTrue(events.isEmpty())
    }

    @Test
    fun `GIVEN the new e-mail WHEN confirmed by the server THEN the pending change is kept and the message is neutral`() {
        val viewModel = viewModel()
        viewModel.openSheet(ProfileSheet.Email)

        viewModel.submitEmail(" Novo@Email.com ", "secret-pass-1")

        assertEquals(listOf("email:Novo@Email.com"), events)
        assertEquals("Novo@Email.com", viewModel.uiState.value.pendingEmail)
        assertEquals("user-1", storedNotices.pendingEmailChange?.userId)
        assertEquals(listOf(ProfileMessage.EmailRequested), messenger.shown.map { it.message })
        assertNull(viewModel.uiState.value.sheet)
    }

    @Test
    fun `GIVEN the same e-mail or an invalid one WHEN submitting THEN nothing is sent`() {
        val viewModel = viewModel()
        viewModel.openSheet(ProfileSheet.Email)

        viewModel.submitEmail("ANA@email.com", "secret-pass-1")
        assertEquals(ProfileError.SameEmail, viewModel.uiState.value.error)
        viewModel.submitEmail("not-an-email", "secret-pass-1")
        assertEquals(ProfileError.InvalidEmail, viewModel.uiState.value.error)

        assertTrue(events.isEmpty())
    }

    @Test
    fun `GIVEN a wrong current password WHEN changing the e-mail THEN the error stays in the sheet and nothing is stored`() {
        val viewModel = viewModel()
        viewModel.openSheet(ProfileSheet.Email)
        failure = AuthError.CurrentPasswordIncorrect()

        viewModel.submitEmail("novo@email.com", "wrong")

        assertEquals(ProfileError.CurrentPasswordIncorrect, viewModel.uiState.value.error)
        assertEquals(ProfileSheet.Email, viewModel.uiState.value.sheet)
        assertFalse(viewModel.uiState.value.submitting)
        assertNull(storedNotices.pendingEmailChange)
        assertTrue(messenger.shown.isEmpty())
    }

    @Test
    fun `GIVEN the rate limit WHEN changing the e-mail THEN the retry time is shown`() {
        val viewModel = viewModel()
        viewModel.openSheet(ProfileSheet.Email)
        failure = AuthError.TooManyRequests(540)

        viewModel.submitEmail("novo@email.com", "secret-pass-1")

        assertEquals(ProfileError.TooManyRequests(540), viewModel.uiState.value.error)
    }

    @Test
    fun `GIVEN a weak new password WHEN submitting THEN nothing is sent`() {
        val viewModel = viewModel()
        viewModel.openSheet(ProfileSheet.Password)

        viewModel.submitPassword("secret-pass-1", "short")
        assertEquals(ProfileError.WeakPassword, viewModel.uiState.value.error)
        viewModel.submitPassword("secret-pass-1", "a1" + "x".repeat(300))
        assertEquals(ProfileError.WeakPassword, viewModel.uiState.value.error)
        viewModel.submitPassword("secret-pass-1", "secret-pass-1")
        assertEquals(ProfileError.SamePassword, viewModel.uiState.value.error)

        assertTrue(events.isEmpty())
    }

    @Test
    fun `GIVEN a valid password change WHEN tapped twice THEN it runs once and a late tap after success is ignored`() {
        val viewModel = viewModel()
        gate = CompletableDeferred()
        viewModel.openSheet(ProfileSheet.Password)

        viewModel.submitPassword("secret-pass-1", "newer-pass-22")
        viewModel.submitPassword("secret-pass-1", "newer-pass-22")
        gate?.complete(Unit)
        viewModel.submitPassword("secret-pass-1", "newer-pass-22")

        assertEquals(listOf("password"), events)
        assertEquals(listOf(ProfileMessage.PasswordChanged), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN an uncertain answer WHEN changing the password THEN the text does not say the old password is valid`() {
        listOf(AuthError.ServiceUnavailable(), AuthError.Network(), AuthError.Unknown(IllegalStateException())).forEach {
            val viewModel = viewModel()
            viewModel.openSheet(ProfileSheet.Password)
            failure = it

            viewModel.submitPassword("secret-pass-1", "newer-pass-22")

            assertEquals(ProfileError.PasswordChangeUnconfirmed, viewModel.uiState.value.error)
            assertEquals(ProfileSheet.Password, viewModel.uiState.value.sheet)
        }
    }

    @Test
    fun `GIVEN an app check refusal WHEN changing the password THEN the error is the generic one`() {
        val viewModel = viewModel()
        viewModel.openSheet(ProfileSheet.Password)
        failure = AuthError.AppNotVerified()

        viewModel.submitPassword("secret-pass-1", "newer-pass-22")

        assertEquals(ProfileError.Unknown, viewModel.uiState.value.error)
    }

    @Test
    fun `GIVEN an app check refusal WHEN deleting THEN the error is the generic one`() {
        val viewModel = viewModel()
        viewModel.openSheet(ProfileSheet.Delete)
        failure = AuthError.AppNotVerified()

        viewModel.submitDelete("secret-pass-1")

        assertEquals(ProfileError.Unknown, viewModel.uiState.value.error)
    }

    @Test
    fun `GIVEN a definitive refusal WHEN changing the password THEN the session keeps and the error is inline`() {
        val viewModel = viewModel()
        viewModel.openSheet(ProfileSheet.Password)
        failure = AuthError.CurrentPasswordIncorrect()

        viewModel.submitPassword("wrong-pass-1", "newer-pass-22")

        assertEquals(ProfileError.CurrentPasswordIncorrect, viewModel.uiState.value.error)
        assertFalse("invalidate" in events)
    }

    @Test
    fun `GIVEN the reset sheet WHEN sending THEN the link goes to the e-mail of the account`() {
        val viewModel = viewModel()
        viewModel.openSheet(ProfileSheet.Reset)

        viewModel.submitReset()

        assertEquals(listOf("reset:ana@email.com"), events)
        assertEquals(listOf(ProfileMessage.ResetSent), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN a social account WHEN opening the password sheets THEN they stay closed`() {
        val viewModel = viewModel(socialUser)

        viewModel.openSheet(ProfileSheet.Email)
        viewModel.openSheet(ProfileSheet.Password)
        viewModel.openSheet(ProfileSheet.Reset)

        assertNull(viewModel.uiState.value.sheet)
    }

    @Test
    fun `GIVEN an account with a password WHEN deleting THEN the password is required and local data goes after the server`() {
        val viewModel = viewModel()
        viewModel.openSheet(ProfileSheet.Delete)

        viewModel.submitDelete(null)
        viewModel.submitDelete("")
        assertTrue(events.isEmpty())
        viewModel.submitDelete("secret-pass-1")

        assertEquals(listOf("delete:secret-pass-1", "erase:user-1", "notices", "invalidate"), events)
    }

    @Test
    fun `GIVEN a social account WHEN deleting THEN the screen confirms first and no password is sent`() {
        val viewModel = viewModel(socialUser)
        viewModel.openSheet(ProfileSheet.Delete)

        viewModel.submitDelete(null)
        viewModel.submitDelete(null)
        assertTrue(viewModel.uiState.value.deleteConfirmVisible)
        assertTrue(events.isEmpty())
        viewModel.confirmDelete()
        viewModel.confirmDelete()

        assertEquals(listOf("delete:none", "erase:user-2", "notices", "invalidate"), events)
    }

    @Test
    fun `GIVEN a social account WHEN confirming without the dialog THEN nothing is deleted`() {
        val viewModel = viewModel(socialUser)
        viewModel.openSheet(ProfileSheet.Delete)

        viewModel.confirmDelete()

        assertTrue(events.isEmpty())
    }

    @Test
    fun `GIVEN a failed or uncertain deletion WHEN it ends THEN nothing local is erased and the session stays`() {
        listOf(AuthError.CurrentPasswordIncorrect(), AuthError.ServiceUnavailable(), AuthError.Network()).forEach {
            events.clear()
            val viewModel = viewModel()
            viewModel.openSheet(ProfileSheet.Delete)
            failure = it

            viewModel.submitDelete("secret-pass-1")

            assertEquals(listOf("delete:secret-pass-1"), events)
            assertFalse(viewModel.uiState.value.submitting)
        }
        failure = AuthError.ServiceUnavailable()
        val viewModel = viewModel()
        viewModel.openSheet(ProfileSheet.Delete)
        viewModel.submitDelete("secret-pass-1")
        assertEquals(ProfileError.DeleteUnconfirmed, viewModel.uiState.value.error)
    }

    @Test
    fun `GIVEN the delete sheet WHEN choosing to export first THEN it closes and opens the export screen`() = kotlinx.coroutines.test.runTest {
        val viewModel = viewModel()
        viewModel.openSheet(ProfileSheet.Delete)

        viewModel.uiEvent.test {
            viewModel.openExport()

            val event = awaitItem()
            assertIs<ProfileUiEvent.NavigateTo>(event)
            assertEquals(ExportDataNavKey, event.navigationModel.navKey)
        }
        assertNull(viewModel.uiState.value.sheet)
    }

    @Test
    fun `GIVEN no local database WHEN choosing to export THEN nothing happens`() {
        val viewModel = viewModel(exportAvailable = false)
        viewModel.openSheet(ProfileSheet.Delete)

        viewModel.openExport()

        assertEquals(ProfileSheet.Delete, viewModel.uiState.value.sheet)
    }

    @Test
    fun `GIVEN intents and state with secrets WHEN printed THEN they reveal nothing`() {
        val printed = listOf(
            ProfileIntent.SubmitPassword("secret-pass-1", "newer-pass-22").toString(),
            ProfileIntent.SubmitEmail("novo@email.com", "secret-pass-1").toString(),
            ProfileIntent.SubmitDelete("secret-pass-1").toString(),
            viewModel().uiState.value.toString(),
        ).joinToString()

        assertFalse(printed.contains("secret") || printed.contains("@") || printed.contains("newer"))
    }
}
