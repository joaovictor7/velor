package app.velor.feature.transactions.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.router.extension.navigateBack
import app.velor.core.router.extension.navigateTo
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.interfaces.RootFeatureNavGraph
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import app.velor.feature.transactions.presentation.ui.edit.TransactionEditScreen
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditViewModel
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

internal class TransactionsLaunchNavGraph(
    private val enabled: Boolean,
    private val ids: IdGenerator,
) : RootFeatureNavGraph {

    override val launchNavKey: NavKey? get() = if (enabled) TransactionEditNavKey(entryId = ids.newId()) else null

    override fun EntryProviderScope<NavKey>.registerEntries() = Unit

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() = Unit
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
    }

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() {
        subclass(TransactionEditNavKey::class, TransactionEditNavKey.serializer())
    }
}
