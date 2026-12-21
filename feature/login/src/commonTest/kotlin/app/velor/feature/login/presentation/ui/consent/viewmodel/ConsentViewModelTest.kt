package app.velor.feature.login.presentation.ui.consent.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.AcceptConsentsUseCase
import app.velor.core.auth.usecase.InvalidateSessionUseCase
import app.velor.core.auth.usecase.ObserveAuthStateUseCase
import app.velor.core.auth.usecase.SignOutUseCase
import app.velor.core.auth.usecase.SyncAccountBestEffortUseCase
import app.velor.core.auth.usecase.SyncAccountUseCase
import app.velor.core.domain.model.auth.Account
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthProvider
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.model.consent.ConsentDocument
import app.velor.core.domain.model.consent.ConsentStatus
import app.velor.core.domain.model.consent.ConsentVersion
import app.velor.core.domain.model.consent.LegalDocuments
import app.velor.core.domain.repository.AccountRepository
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.ConsentRepository
import app.velor.core.testing.BaseTest
import app.velor.core.testing.messaging.RecordingMessenger
import app.velor.core.testing.provider.FakeLegalDocumentsProvider
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.ConsentScreenAnalytic
import app.velor.feature.login.presentation.message.LoginMessage
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.answering.throws
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.mock
import dev.mokkery.verify.VerifyMode
import dev.mokkery.verifySuspend
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConsentViewModelTest : BaseTest() {

    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val auth = mock<AuthRepository>(MockMode.autoUnit)
    private val accounts = mock<AccountRepository>(MockMode.autoUnit)
    private val consents = mock<ConsentRepository>(MockMode.autoUnit)
    private val messenger = RecordingMessenger<LoginMessage>()
    private val legal = FakeLegalDocumentsProvider(LegalDocuments("dev-1", "dev-1", "https://velor.app/terms", null))
    private val bothPending = ConsentStatus(
        listOf(ConsentVersion(ConsentDocument.TERMS, "dev-1"), ConsentVersion(ConsentDocument.PRIVACY, "dev-1")),
    )
    private val account = Account("user-1", "ana@email.com", true, listOf(AuthProvider.PASSWORD), "2026-01-01")

    private fun user(provider: AuthProvider = AuthProvider.GOOGLE, consent: ConsentStatus? = bothPending) =
        AuthUser("user-1", "ana@email.com", "Ana Souza", true, listOf(provider), consent)

    private fun viewModel(user: AuthUser = user()): ConsentViewModel {
        every { auth.authState } returns MutableStateFlow<AuthState>(AuthState.SignedIn(user))
        everySuspend { accounts.syncAccount() } returns account
        everySuspend { consents.accept(any()) } returns ConsentStatus(emptyList())
        return ConsentViewModel(
            analyticSender = analyticSender,
            observeAuthStateUseCase = ObserveAuthStateUseCase(auth),
            acceptConsentsUseCase = AcceptConsentsUseCase(
                auth,
                consents,
                legal,
                SyncAccountBestEffortUseCase(SyncAccountUseCase(accounts)),
            ),
            signOutUseCase = SignOutUseCase(auth),
            invalidateSessionUseCase = InvalidateSessionUseCase(auth),
            legalDocumentsProvider = legal,
            messenger = messenger,
            asyncTaskUtils = AsyncTaskUtils(analyticSender, ConsentScreenAnalytic),
        )
    }

    private fun shown() = messenger.shown.map { it.message }

    @Test
    fun `GIVEN a Google user WHEN opening the step THEN it shows the provider logo the name and the e-mail`() {
        val state = viewModel().uiState.value

        assertTrue(state.isGoogle)
        assertEquals("A", state.initial)
        assertEquals("Ana Souza", state.name)
        assertEquals("ana@email.com", state.email)
    }

    @Test
    fun `GIVEN an e-mail user WHEN opening the step THEN the letter comes from the name`() {
        val state = viewModel(user(AuthProvider.PASSWORD)).uiState.value

        assertFalse(state.isGoogle)
        assertEquals("A", state.initial)
    }

    @Test
    fun `GIVEN two pending documents WHEN opening the step THEN each row opens only when it has a link`() {
        val rows = viewModel().uiState.value.documents

        assertEquals(
            listOf(
                ConsentDocumentRow(ConsentDocument.TERMS, "https://velor.app/terms"),
                ConsentDocumentRow(ConsentDocument.PRIVACY, null),
            ),
            rows,
        )
    }

    @Test
    fun `GIVEN only the privacy pending WHEN accepting THEN only it is sent`() = runTest {
        val pending = ConsentStatus(listOf(ConsentVersion(ConsentDocument.PRIVACY, "dev-1")))
        val viewModel = viewModel(user(consent = pending))

        viewModel.accept()

        verifySuspend { consents.accept(listOf(ConsentVersion(ConsentDocument.PRIVACY, "dev-1"))) }
        assertFalse(viewModel.uiState.value.isAccepting)
        assertEquals(emptyList(), shown())
    }

    @Test
    fun `GIVEN two pending documents WHEN accepting THEN both go with the embedded versions`() = runTest {
        viewModel().accept()

        verifySuspend {
            consents.accept(
                listOf(
                    ConsentVersion(ConsentDocument.TERMS, "dev-1"),
                    ConsentVersion(ConsentDocument.PRIVACY, "dev-1"),
                ),
            )
        }
    }

    @Test
    fun `GIVEN a version the server refuses WHEN accepting THEN it reloads the state and asks again`() = runTest {
        val viewModel = viewModel()
        everySuspend { consents.accept(any()) } throws AuthError.ConsentVersionMismatch()

        viewModel.accept()

        verifySuspend { accounts.syncAccount() }
        assertEquals(listOf(LoginMessage.ConsentOutdated), shown())
        assertFalse(viewModel.uiState.value.isBusy)
    }

    @Test
    fun `GIVEN no connection WHEN accepting THEN the network message shows and the step stays`() = runTest {
        val viewModel = viewModel()
        everySuspend { consents.accept(any()) } throws AuthError.Network()

        viewModel.accept()

        assertEquals(listOf(LoginMessage.NetworkError), shown())
        assertFalse(viewModel.uiState.value.isBusy)
        verifySuspend(VerifyMode.not) { auth.signOut() }
    }

    @Test
    fun `GIVEN an unexpected failure WHEN accepting THEN the generic message shows`() = runTest {
        val viewModel = viewModel()
        everySuspend { consents.accept(any()) } throws AuthError.ServiceUnavailable()

        viewModel.accept()

        assertEquals(listOf(LoginMessage.UnknownError), shown())
    }

    @Test
    fun `GIVEN a rejected session WHEN accepting THEN the session is invalidated`() = runTest {
        val viewModel = viewModel()
        everySuspend { consents.accept(any()) } throws AuthError.InvalidSession()

        viewModel.accept()

        verifySuspend { auth.invalidateSession() }
        assertEquals(emptyList(), shown())
    }

    @Test
    fun `GIVEN the step WHEN cancelling THEN the person signs out without accepting`() = runTest {
        val viewModel = viewModel()

        viewModel.cancel()

        verifySuspend { auth.signOut() }
        verifySuspend(VerifyMode.not) { consents.accept(any()) }
        assertFalse(viewModel.uiState.value.isBusy)
    }
}
