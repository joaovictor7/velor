package app.velor.feature.settings.navigation

import app.velor.core.router.navkey.settings.NotificationSettingsNavKey
import app.velor.feature.settings.presentation.ui.notifications.NotificationSettingsScreen
import app.velor.feature.settings.presentation.ui.notifications.viewmodel.NotificationSettingsViewModel
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.router.extension.navigateBack
import app.velor.core.router.extension.navigateTo
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.navkey.settings.ExportDataNavKey
import app.velor.core.router.navkey.settings.ImportDataNavKey
import app.velor.core.router.navkey.settings.SettingsNavKey
import app.velor.core.router.navkey.settings.SyncNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import app.velor.feature.settings.presentation.ui.dataexport.ExportScreen
import app.velor.feature.settings.presentation.ui.dataexport.ExportViewModel
import app.velor.feature.settings.presentation.ui.dataimport.ImportScreen
import app.velor.feature.settings.presentation.ui.dataimport.ImportViewModel
import app.velor.feature.settings.presentation.ui.settings.SettingsScreen
import app.velor.feature.settings.presentation.ui.settings.viewmodel.SettingsViewModel
import app.velor.feature.settings.presentation.ui.sync.SyncScreen
import app.velor.feature.settings.presentation.ui.sync.viewmodel.SyncViewModel
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import org.koin.compose.viewmodel.koinViewModel

internal class NavGraphImpl : NavGraph {
    override fun EntryProviderScope<NavKey>.registerEntries() {
        entry<SettingsNavKey> { _ ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<SettingsViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            SettingsScreen(
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onNavigate = navBackStack::navigateTo,
                onBack = navBackStack::navigateBack,
            )
        }
        entry<NotificationSettingsNavKey> { _ ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<NotificationSettingsViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            NotificationSettingsScreen(
                uiState = uiState,
                onExecuteIntent = viewModel::executeIntent,
                onBack = navBackStack::navigateBack,
            )
        }
        entry<SyncNavKey> { _ ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<SyncViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            SyncScreen(
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onNavigate = navBackStack::navigateTo,
                onBack = navBackStack::navigateBack,
            )
        }
        entry<ExportDataNavKey> { _ ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<ExportViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            ExportScreen(
                uiState = uiState,
                onExecuteIntent = viewModel::executeIntent,
                onBack = navBackStack::navigateBack,
            )
        }
        entry<ImportDataNavKey> { _ ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<ImportViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            ImportScreen(
                uiState = uiState,
                onExecuteIntent = viewModel::executeIntent,
                onBack = navBackStack::navigateBack,
            )
        }
    }

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() {
        subclass(SettingsNavKey::class, SettingsNavKey.serializer())
        subclass(SyncNavKey::class, SyncNavKey.serializer())
        subclass(NotificationSettingsNavKey::class, NotificationSettingsNavKey.serializer())
        subclass(ExportDataNavKey::class, ExportDataNavKey.serializer())
        subclass(ImportDataNavKey::class, ImportDataNavKey.serializer())
    }
}
