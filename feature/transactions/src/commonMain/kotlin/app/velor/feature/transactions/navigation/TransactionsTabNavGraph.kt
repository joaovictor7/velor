package app.velor.feature.transactions.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.extension.currentNavKey
import app.velor.core.router.extension.navigateTo
import app.velor.core.router.interfaces.RootFeatureNavGraph
import app.velor.core.router.model.RootTab
import app.velor.core.router.navkey.root.RootNavKey
import app.velor.core.router.navkey.transactions.LedgerTabNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import app.velor.core.router.navstack.systemBackStepsWithinScreens
import app.velor.feature.transactions.presentation.ui.ledger.LedgerScreen
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerIntent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerViewModel
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import org.koin.compose.viewmodel.koinViewModel

internal class TransactionsTabNavGraph : RootFeatureNavGraph {

    override val tabs = listOf(RootTab(RootTabSlot.LEDGER, LedgerTabNavKey))

    override fun EntryProviderScope<NavKey>.registerEntries() {
        entry<LedgerTabNavKey> { _ ->
            val mainBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<LedgerViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            val onTop = mainBackStack.currentNavKey == RootNavKey
            LedgerScreen(
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onNavigate = mainBackStack::navigateTo,
                closesSearchOnBack = systemBackStepsWithinScreens && onTop,
                onTop = onTop,
                detail = { id, docked ->
                    TransactionPaneHost(
                        id = id,
                        docked = docked,
                        onNavigate = {
                            if (mainBackStack.currentNavKey == RootNavKey) mainBackStack.navigateTo(it)
                        },
                        onClose = { viewModel.executeIntent(LedgerIntent.CloseEntry(it)) },
                    )
                },
            )
        }
    }

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() {
        subclass(LedgerTabNavKey::class, LedgerTabNavKey.serializer())
    }
}
