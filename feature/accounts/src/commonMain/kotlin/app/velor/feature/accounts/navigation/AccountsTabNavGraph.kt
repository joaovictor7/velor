package app.velor.feature.accounts.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.extension.navigateTo
import app.velor.core.router.interfaces.RootFeatureNavGraph
import app.velor.core.router.model.RootTab
import app.velor.core.router.navkey.accounts.AccountsNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import app.velor.feature.accounts.presentation.ui.accounts.AccountsScreen
import app.velor.feature.accounts.presentation.ui.accounts.viewmodel.AccountsViewModel
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import org.koin.compose.viewmodel.koinViewModel

internal class AccountsTabNavGraph(enabled: Boolean) : RootFeatureNavGraph {

    override val tabs = if (enabled) listOf(RootTab(RootTabSlot.ACCOUNTS, AccountsNavKey)) else emptyList()

    override fun EntryProviderScope<NavKey>.registerEntries() {
        entry<AccountsNavKey> { _ ->
            val mainBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<AccountsViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            AccountsScreen(
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onNavigate = mainBackStack::navigateTo,
            )
        }
    }

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() {
        subclass(AccountsNavKey::class, AccountsNavKey.serializer())
    }
}
