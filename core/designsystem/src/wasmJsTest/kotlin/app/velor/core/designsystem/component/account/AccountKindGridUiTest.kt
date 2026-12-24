package app.velor.core.designsystem.component.account

import androidx.compose.ui.test.hasText
import app.velor.core.testing.ui.awaitNode
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.velor.core.designsystem.assertWhole
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.account_kind_benefit
import app.velor.core.designsystem.resources.account_kind_cash
import app.velor.core.designsystem.resources.account_kind_checking_short
import app.velor.core.designsystem.resources.account_kind_crypto
import app.velor.core.designsystem.resources.account_kind_international_short
import app.velor.core.designsystem.resources.account_kind_investment
import app.velor.core.designsystem.resources.account_kind_other
import app.velor.core.designsystem.resources.account_kind_savings_short
import app.velor.core.testing.ui.setThemedContent
import app.velor.core.domain.finance.model.AccountKind
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class AccountKindGridUiTest {

    @Test
    fun showsTheEightKindsWhole() = phoneUiTest { assertEightKindsWhole() }

    @Test
    fun showsTheEightKindsWholeAtLargeText() = phoneUiTest(fontScale = 1.5f) { assertEightKindsWhole() }

    @Test
    fun choosingAKindMarksIt() = phoneUiTest {
        var chosen: AccountKind? = null
        setThemedContent {
            var selected by remember { mutableStateOf<AccountKind?>(AccountKind.CHECKING) }
            AccountKindGrid(selected = selected, onSelect = { selected = it; chosen = it })
        }
        val checking = getString(Res.string.account_kind_checking_short)
        val cash = getString(Res.string.account_kind_cash)
        awaitNode(hasText(checking))
        awaitNode(hasText(cash))

        onNodeWithText(cash).performClick()

        assertEquals(AccountKind.CASH, chosen)
        onNodeWithText(cash).assertIsSelected()
        onNodeWithText(checking).assertIsNotSelected()
    }

    private suspend fun SkikoComposeUiTest.assertEightKindsWhole() {
        setThemedContent { AccountKindGrid(selected = null, onSelect = {}) }
        val names = listOf(
            Res.string.account_kind_checking_short,
            Res.string.account_kind_savings_short,
            Res.string.account_kind_cash,
            Res.string.account_kind_benefit,
            Res.string.account_kind_investment,
            Res.string.account_kind_crypto,
            Res.string.account_kind_international_short,
            Res.string.account_kind_other,
        ).map { getString(it) }
        names.forEach { awaitNode(hasText(it)) }

        assertEquals(AccountKind.entries.size, names.size)
        names.forEach {
            onNodeWithText(it).assertWhole()
            onNodeWithText(it, useUnmergedTree = true).assertWhole()
        }
    }
}
