package app.velor.core.auth.usecase

import app.velor.core.domain.model.auth.Account
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthProvider
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.model.consent.ConsentDocument
import app.velor.core.domain.model.consent.ConsentStatus
import app.velor.core.domain.model.consent.ConsentVersion
import app.velor.core.domain.repository.AccountRepository
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.ConsentRepository
import app.velor.core.testing.provider.FakeLegalDocumentsProvider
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
import kotlin.test.assertFailsWith

class AcceptConsentsUseCaseTest {

    private val auth = mock<AuthRepository>(MockMode.autoUnit)
    private val consents = mock<ConsentRepository>(MockMode.autoUnit)
    private val accounts = mock<AccountRepository>(MockMode.autoUnit)
    private val account = Account("user-1", "ana@email.com", true, listOf(AuthProvider.PASSWORD), "2026-01-01")

    private fun useCase(consent: ConsentStatus?): AcceptConsentsUseCase {
        val user = AuthUser("user-1", "ana@email.com", "Ana", true, listOf(AuthProvider.PASSWORD), consent)
        every { auth.authState } returns MutableStateFlow<AuthState>(AuthState.SignedIn(user))
        everySuspend { accounts.syncAccount() } returns account
        everySuspend { consents.accept(any()) } returns ConsentStatus(emptyList())
        return AcceptConsentsUseCase(
            auth,
            consents,
            FakeLegalDocumentsProvider(),
            SyncAccountBestEffortUseCase(SyncAccountUseCase(accounts)),
        )
    }

    @Test
    fun `GIVEN pending documents WHEN accepting THEN only those go with the embedded versions`() = runTest {
        val pending = ConsentStatus(listOf(ConsentVersion(ConsentDocument.PRIVACY, "2026-09")))

        useCase(pending)()

        verifySuspend { consents.accept(listOf(ConsentVersion(ConsentDocument.PRIVACY, "dev-1"))) }
    }

    @Test
    fun `GIVEN nothing pending WHEN accepting THEN nothing is sent`() = runTest {
        useCase(ConsentStatus(emptyList()))()
        useCase(null)()

        verifySuspend(VerifyMode.not) { consents.accept(any()) }
    }

    @Test
    fun `GIVEN a version the server refuses WHEN accepting THEN it reloads the account once and fails`() = runTest {
        val pending = ConsentStatus(listOf(ConsentVersion(ConsentDocument.TERMS, "2026-09")))
        val useCase = useCase(pending)
        everySuspend { consents.accept(any()) } throws AuthError.ConsentVersionMismatch()

        assertFailsWith<AuthError.ConsentVersionMismatch> { useCase() }

        verifySuspend { accounts.syncAccount() }
    }

    @Test
    fun `GIVEN no connection WHEN accepting THEN the error comes out and the account is not reloaded`() = runTest {
        val pending = ConsentStatus(listOf(ConsentVersion(ConsentDocument.TERMS, "2026-09")))
        val useCase = useCase(pending)
        everySuspend { consents.accept(any()) } throws AuthError.Network()

        assertFailsWith<AuthError.Network> { useCase() }

        verifySuspend(VerifyMode.not) { accounts.syncAccount() }
    }
}
