package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.transactions.analytic.screen.TransactionEditScreenAnalytic
import app.velor.feature.transactions.domain.quickentry.GetQuickEntryContextUseCase
import app.velor.feature.transactions.domain.quickentry.InterpretQuickEntryUseCase
import app.velor.feature.transactions.domain.quickentry.QE_ACCOUNTS
import app.velor.feature.transactions.domain.quickentry.QE_CATEGORIES
import app.velor.feature.transactions.presentation.TEST_NOW
import app.velor.feature.transactions.presentation.TEST_TODAY
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QuickEntryTextRecoveryTest : BaseTest() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val state = MutableStateFlow(TransactionEditUiState(quick = QuickEntryState(enabled = true)))

    private fun quickText(failures: Int): QuickEntryText {
        val stored = FakeFinancialAccountRepository(QE_ACCOUNTS)
        var remaining = failures
        val accounts = object : FinancialAccountRepository by stored {
            override fun observeAll(): Flow<List<FinancialAccount>> = flow {
                if (remaining-- > 0) error("read failed")
                emitAll(stored.observeAll())
            }
        }
        val source = GetQuickEntryContextUseCase(
            accounts,
            FakeCategoryRepository(QE_CATEGORIES),
            FakeFinancialTransactionRepository(),
            FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW),
            Dispatchers.Unconfined,
        )
        return QuickEntryText(
            state = state,
            scope = scope,
            interpret = InterpretQuickEntryUseCase(),
            contextSource = source,
            asyncTaskUtils = AsyncTaskUtils(mock<AnalyticSender>(MockMode.autoUnit), TransactionEditScreenAnalytic),
            suggestionDispatcher = Dispatchers.Unconfined,
        )
    }

    private fun QuickEntryText.type(text: String) {
        state.update { it.copy(form = it.form.copy(description = text)) }
        onTextChanged(text)
    }

    @Test
    fun `GIVEN a context read that failed WHEN the person keeps typing THEN the card source recovers`() {
        val quick = quickText(failures = 1)
        quick.type("mercado 160")
        assertNull(state.value.quick.draft)
        quick.type("mercado 160 nubank")
        assertNotNull(state.value.quick.draft)
        scope.cancel()
    }

    @Test
    fun `GIVEN a working context WHEN typing the start of a word THEN suggestions show and clear on a space`() {
        val quick = quickText(failures = 0)
        quick.type("mercado ont")
        assertEquals(listOf("ontem"), state.value.quick.suggestions.map { it.text })
        quick.type("mercado ontem ")
        assertTrue(state.value.quick.suggestions.isEmpty())
        scope.cancel()
    }
}
