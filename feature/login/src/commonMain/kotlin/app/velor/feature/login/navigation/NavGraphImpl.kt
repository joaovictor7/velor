package app.velor.feature.login.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.router.extension.navigateBack
import app.velor.core.router.extension.navigateTo
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.navkey.login.CheckEmailNavKey
import app.velor.core.router.navkey.login.ConsentNavKey
import app.velor.core.router.navkey.login.DevServerNavKey
import app.velor.core.router.navkey.login.SignInNavKey
import app.velor.core.router.navkey.login.SignUpNameNavKey
import app.velor.core.router.navkey.login.SignUpPasswordNavKey
import app.velor.core.router.navkey.login.UnavailableNavKey
import app.velor.core.router.navkey.login.WelcomeNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import app.velor.feature.login.presentation.ui.checkemail.CheckEmailScreen
import app.velor.feature.login.presentation.ui.checkemail.viewmodel.CheckEmailViewModel
import app.velor.feature.login.presentation.ui.consent.ConsentScreen
import app.velor.feature.login.presentation.ui.consent.viewmodel.ConsentViewModel
import app.velor.feature.login.presentation.ui.devserver.DevServerScreen
import app.velor.feature.login.presentation.ui.devserver.viewmodel.DevServerViewModel
import app.velor.feature.login.presentation.ui.lastaccess.LastAccessViewModel
import app.velor.feature.login.presentation.ui.signin.SignInScreen
import app.velor.feature.login.presentation.ui.signin.viewmodel.SignInViewModel
import app.velor.feature.login.presentation.ui.signupname.SignUpNameScreen
import app.velor.feature.login.presentation.ui.signupname.viewmodel.SignUpNameViewModel
import app.velor.feature.login.presentation.ui.signuppassword.SignUpPasswordScreen
import app.velor.feature.login.presentation.ui.signuppassword.viewmodel.SignUpPasswordViewModel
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
            val lastAccess by koinViewModel<LastAccessViewModel>().state.collectAsStateWithLifecycle()
            WelcomeScreen(
                lastAccess = lastAccess,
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
            val lastAccess by koinViewModel<LastAccessViewModel>().state.collectAsStateWithLifecycle()
            SignInScreen(
                lastAccess = lastAccess,
                uiState = uiState,
                onExecuteIntent = viewModel::executeIntent,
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
        entry<SignUpNameNavKey> { _ ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<SignUpNameViewModel>()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            val lastAccess by koinViewModel<LastAccessViewModel>().state.collectAsStateWithLifecycle()
            SignUpNameScreen(
                lastAccess = lastAccess,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onNavigate = navBackStack::navigateTo,
                onBack = navBackStack::navigateBack,
            )
        }
        entry<SignUpPasswordNavKey> { key ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<SignUpPasswordViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            val lastAccess by koinViewModel<LastAccessViewModel>().state.collectAsStateWithLifecycle()
            SignUpPasswordScreen(
                lastAccess = lastAccess,
                displayName = key.displayName,
                email = key.email,
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onNavigate = navBackStack::navigateTo,
                onBack = navBackStack::navigateBack,
            )
        }
        entry<CheckEmailNavKey> { _ ->
            val viewModel = koinViewModel<CheckEmailViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            val lastAccess by koinViewModel<LastAccessViewModel>().state.collectAsStateWithLifecycle()
            CheckEmailScreen(
                lastAccess = lastAccess,
                uiState = uiState,
                onExecuteIntent = viewModel::executeIntent,
            )
        }
        entry<ConsentNavKey> { _ ->
            val viewModel = koinViewModel<ConsentViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            val lastAccess by koinViewModel<LastAccessViewModel>().state.collectAsStateWithLifecycle()
            ConsentScreen(
                lastAccess = lastAccess,
                uiState = uiState,
                onExecuteIntent = viewModel::executeIntent,
            )
        }
    }

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() {
        subclass(WelcomeNavKey::class, WelcomeNavKey.serializer())
        subclass(SignInNavKey::class, SignInNavKey.serializer())
        subclass(UnavailableNavKey::class, UnavailableNavKey.serializer())
        subclass(SignUpNameNavKey::class, SignUpNameNavKey.serializer())
        subclass(SignUpPasswordNavKey::class, SignUpPasswordNavKey.serializer())
        subclass(CheckEmailNavKey::class, CheckEmailNavKey.serializer())
        subclass(ConsentNavKey::class, ConsentNavKey.serializer())
        if (bffEndpointRepository.isOverrideAllowed) {
            subclass(DevServerNavKey::class, DevServerNavKey.serializer())
        }
    }
}
