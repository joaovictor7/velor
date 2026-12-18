package app.velor.feature.login.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.router.extension.navigateBack
import app.velor.core.router.extension.navigateTo
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.navkey.login.CheckEmailNavKey
import app.velor.core.router.navkey.login.DevServerNavKey
import app.velor.core.router.navkey.login.SignInNavKey
import app.velor.core.router.navkey.login.SignUpNameNavKey
import app.velor.core.router.navkey.login.SignUpPasswordNavKey
import app.velor.core.router.navkey.login.UnavailableNavKey
import app.velor.core.router.navkey.login.WelcomeNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import app.velor.feature.login.presentation.ui.devserver.DevServerScreen
import app.velor.feature.login.presentation.ui.devserver.viewmodel.DevServerViewModel
import app.velor.feature.login.presentation.ui.signin.SignInScreen
import app.velor.feature.login.presentation.ui.signin.viewmodel.SignInViewModel
import app.velor.feature.login.presentation.ui.unavailable.UnavailableScreen
import app.velor.feature.login.presentation.ui.unavailable.viewmodel.UnavailableViewModel
import app.velor.feature.login.presentation.ui.welcome.WelcomeScreen
import app.velor.feature.login.presentation.ui.welcome.viewmodel.WelcomeViewModel
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import org.koin.compose.viewmodel.koinViewModel

internal class NavGraphImpl(
    private val bffEndpointRepository: BffEndpointRepository,
) : NavGraph {

    override fun EntryProviderScope<NavKey>.registerEntries() {
        entry<WelcomeNavKey> { _ ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<WelcomeViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            WelcomeScreen(
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onNavigate = navBackStack::navigateTo,
            )
        }
        entry<SignInNavKey> { _ ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<SignInViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            SignInScreen(
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onNavigate = navBackStack::navigateTo,
                onBack = navBackStack::navigateBack,
            )
        }
        entry<UnavailableNavKey> { _ ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<UnavailableViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            UnavailableScreen(
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onNavigate = navBackStack::navigateTo,
            )
        }
        if (bffEndpointRepository.isOverrideAllowed) {
            entry<DevServerNavKey> { _ ->
                val navBackStack = LocalMainNavBackStack.current
                val viewModel = koinViewModel<DevServerViewModel>()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
                DevServerScreen(
                    uiState = uiState,
                    onExecuteIntent = viewModel::executeIntent,
                    onBack = navBackStack::navigateBack,
                )
            }
        }
        entry<SignUpNameNavKey> { _ -> PendingScreen() }
        entry<SignUpPasswordNavKey> { _ -> PendingScreen() }
        entry<CheckEmailNavKey> { _ -> PendingScreen() }
    }

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() {
        subclass(WelcomeNavKey::class, WelcomeNavKey.serializer())
        subclass(SignInNavKey::class, SignInNavKey.serializer())
        subclass(UnavailableNavKey::class, UnavailableNavKey.serializer())
        subclass(SignUpNameNavKey::class, SignUpNameNavKey.serializer())
        subclass(SignUpPasswordNavKey::class, SignUpPasswordNavKey.serializer())
        subclass(CheckEmailNavKey::class, CheckEmailNavKey.serializer())
        if (bffEndpointRepository.isOverrideAllowed) {
            subclass(DevServerNavKey::class, DevServerNavKey.serializer())
        }
    }
}

@Composable
private fun PendingScreen() {
    Box(modifier = Modifier.fillMaxSize())
}
