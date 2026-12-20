package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ArchiveAccountUseCaseTest {

    private val accounts = FakeFinancialAccountRepository(listOf(account("a"), account("old", archived = true)))
    private val archive = ArchiveAccountUseCase(accounts, FakeFinanceClock(today = TODAY, now = NOW))

    @Test
    fun `GIVEN an active account WHEN archiving THEN it is archived and the undo brings it back`() = runTest {
        val outcome = assertIs<ArchiveAccountUseCase.Outcome.Archived>(archive("a"))

        assertTrue(accounts.get("a")!!.isArchived)
        outcome.undo()
        assertFalse(accounts.get("a")!!.isArchived)
    }

    @Test
    fun `GIVEN an archived account WHEN archiving THEN it is brought back and the undo archives it again`() = runTest {
        val outcome = assertIs<ArchiveAccountUseCase.Outcome.Unarchived>(archive("old"))

        assertNull(accounts.get("old")!!.archivedAt)
        outcome.undo()
        assertNotNull(accounts.get("old")!!.archivedAt)
        assertEquals(NOW, accounts.get("old")!!.archivedAt)
    }

    @Test
    fun `GIVEN an unknown account WHEN archiving THEN nothing is written`() = runTest {
        assertEquals(ArchiveAccountUseCase.Outcome.NotFound, archive("missing"))
    }
}
