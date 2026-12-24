package app.velor.feature.transactions.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import app.velor.core.designsystem.component.sheet.SheetSceneStrategy
import app.velor.core.router.navkey.transactions.TransactionDetailNavKey
import kotlin.test.Test
import kotlin.test.assertEquals

class TransactionsNavGraphTest {

    private val provider = entryProvider<NavKey> {
        with(TransactionsNavGraph()) { registerEntries() }
    }

    @Test
    fun `GIVEN the detail key WHEN building its entry THEN it is marked to open in a sheet`() {
        assertEquals(SheetSceneStrategy.sheet(), provider(TransactionDetailNavKey("x")).metadata)
    }

    @Test
    fun `GIVEN the detail over an account WHEN it closes twice THEN only the detail leaves the stack`() {
        val detail = TransactionDetailNavKey("x")
        val stack = NavBackStack<NavKey>(Root, Account, detail)

        stack.closeDetail(detail)
        stack.closeDetail(detail)

        assertEquals(listOf<NavKey>(Root, Account), stack.toList())
    }

    private data object Root : NavKey

    private data object Account : NavKey
}
