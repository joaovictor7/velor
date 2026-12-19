package app.velor.feature.transactions.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.extension.navigateTo
import app.velor.core.router.interfaces.RootFeatureNavGraph
import app.velor.core.router.model.RootTab
import app.velor.core.router.navkey.transactions.LedgerTabNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import app.velor.feature.transactions.presentation.ui.ledger.LedgerScreen
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerViewModel
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import org.koin.compose.viewmodel.koinViewModel

internal class TransactionsTabNavGraph(enabled: Boolean) : RootFeatureNavGraph {

    override val tabs = if (enabled) listOf(RootTab(RootTabSlot.LEDGER, LedgerTabNavKey)) else emptyList()

    override fun EntryProviderScope<NavKey>.registerEntries() {
        entry<LedgerTabNavKey> { _ ->
            val mainBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<LedgerViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            LedgerScreen(
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onNavigate = mainBackStack::navigateTo,
            )
        }
    }

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() {
        subclass(LedgerTabNavKey::class, LedgerTabNavKey.serializer())
    }
}
