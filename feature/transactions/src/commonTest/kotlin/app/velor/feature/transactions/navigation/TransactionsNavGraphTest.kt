package app.velor.feature.transactions.navigation

import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import app.velor.core.designsystem.component.sheet.SheetSceneStrategy
import app.velor.core.router.navkey.transactions.LedgerNavKey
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
    fun `GIVEN the ledger key WHEN building its entry THEN it is a full screen`() {
        assertEquals(emptyMap(), provider(LedgerNavKey()).metadata)
    }
}
