package app.velor.feature.accounts.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.designsystem.component.toast.ToastCenter
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.core.router.extension.navigateBack
import app.velor.core.router.extension.navigateTo
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.navkey.accounts.AccountDetailNavKey
import app.velor.core.router.navkey.accounts.AccountEditNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import app.velor.feature.accounts.presentation.ui.detail.AccountDetailScreen
import app.velor.feature.accounts.presentation.ui.detail.viewmodel.AccountDetailViewModel
import app.velor.feature.accounts.presentation.ui.edit.AccountEditScreen
import app.velor.feature.accounts.presentation.ui.edit.viewmodel.AccountEditViewModel
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

internal class AccountsNavGraph : NavGraph {
    override fun EntryProviderScope<NavKey>.registerEntries() {
        entry<AccountDetailNavKey> { key ->
            val navBackStack = LocalMainNavBackStack.current
            val toastCenter = koinInject<ToastCenter>()
            val viewModel = koinViewModel<AccountDetailViewModel>(parameters = { parametersOf(key.accountId) })
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            AccountDetailScreen(
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onNavigate = navBackStack::navigateTo,
                onBack = navBackStack::navigateBack,
                onShowToast = { message, actionLabel, onAction ->
                    toastCenter.show(message, ToastKind.Success, actionLabel, onAction)
                },
            )
        }
        entry<AccountEditNavKey> { key ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<AccountEditViewModel>(
                parameters = { parametersOf(*listOfNotNull(key.accountId).toTypedArray()) },
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            AccountEditScreen(
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onBack = navBackStack::navigateBack,
            )
        }
    }

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() {
        subclass(AccountDetailNavKey::class, AccountDetailNavKey.serializer())
        subclass(AccountEditNavKey::class, AccountEditNavKey.serializer())
    }
}
