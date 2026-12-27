package app.velor.feature.transactions.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.router.navstack.systemBackStepsWithinScreens
import app.velor.core.router.extension.navigateBack
import app.velor.core.router.extension.navigateTo
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.interfaces.RootFeatureNavGraph
import app.velor.core.router.navkey.transactions.LedgerNavKey
import app.velor.core.router.navkey.transactions.TransactionDetailNavKey
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.sheet.SheetSceneStrategy
import app.velor.feature.transactions.presentation.ui.detail.TransactionDetailScreen
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransactionDetailViewModel
import app.velor.feature.transactions.presentation.ui.ledger.LedgerScreen
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerIntent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerViewModel
import app.velor.core.router.extension.currentNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import app.velor.feature.transactions.presentation.ui.edit.TransactionEditScreen
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditViewModel
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import app.velor.core.router.navkey.transactions.TransactionEntryKind

internal class TransactionsLaunchNavGraph(private val ids: IdGenerator) : RootFeatureNavGraph {

    override fun launchNavKey(kind: TransactionEntryKind): NavKey =
        TransactionEditNavKey(kind = kind, entryId = ids.newId())

    override fun EntryProviderScope<NavKey>.registerEntries() = Unit

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() = Unit
}

internal fun NavBackStack<NavKey>.closeDetail(key: TransactionDetailNavKey) {
    if (currentNavKey == key) navigateBack()
}

internal class TransactionsNavGraph : NavGraph {
    override fun EntryProviderScope<NavKey>.registerEntries() {
        entry<TransactionEditNavKey> { key ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<TransactionEditViewModel>(parameters = { parametersOf(key) })
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            TransactionEditScreen(
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onNavigate = navBackStack::navigateTo,
                onBack = navBackStack::navigateBack,
            )
        }
        entry<LedgerNavKey> { key ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<LedgerViewModel>(parameters = { parametersOf(key) })
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            val onTop = navBackStack.currentNavKey == key
            AppScaffold {
                LedgerScreen(
                    uiState = uiState,
                    uiEvent = viewModel.uiEvent,
                    onExecuteIntent = viewModel::executeIntent,
                    onNavigate = navBackStack::navigateTo,
                    onBack = navBackStack::navigateBack,
                    closesSearchOnBack = systemBackStepsWithinScreens && onTop,
                    onTop = onTop,
                    detail = { id, docked ->
                        TransactionPaneHost(
                            id = id,
                            docked = docked,
                            onNavigate = { if (navBackStack.currentNavKey == key) navBackStack.navigateTo(it) },
                            onClose = { viewModel.executeIntent(LedgerIntent.CloseEntry(it)) },
                        )
                    },
                )
            }
        }
        entry<TransactionDetailNavKey>(metadata = SheetSceneStrategy.sheet()) { key ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<TransactionDetailViewModel>(parameters = { parametersOf(key.transactionId) })
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            TransactionDetailScreen(
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onNavigate = { if (navBackStack.currentNavKey == key) navBackStack.navigateTo(it) },
                onBack = { navBackStack.closeDetail(key) },
            )
        }
    }

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() {
        subclass(TransactionEditNavKey::class, TransactionEditNavKey.serializer())
        subclass(LedgerNavKey::class, LedgerNavKey.serializer())
        subclass(TransactionDetailNavKey::class, TransactionDetailNavKey.serializer())
    }
}
