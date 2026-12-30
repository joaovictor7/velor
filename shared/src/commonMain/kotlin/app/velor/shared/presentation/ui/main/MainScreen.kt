package app.velor.shared.presentation.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.velor.core.designsystem.component.scaffold.rememberOpaqueNavEntryDecorator
import app.velor.core.designsystem.component.sheet.SheetSceneStrategy
import app.velor.core.designsystem.component.toast.ToastCenter
import app.velor.core.designsystem.component.toast.ToastProvider
import app.velor.core.designsystem.composition.LocalReduceMotion
import app.velor.core.designsystem.composition.PrivacyProvider
import app.velor.core.designsystem.extension.dismissKeyboardOnOutsideTouch
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowSizeProvider
import app.velor.core.router.extension.navigateTo
import app.velor.core.router.extension.resumeAt
import app.velor.core.router.extension.showAboveRoot
import app.velor.core.router.extension.showOnTop
import app.velor.core.router.navkey.OngoingWorkNavKey
import app.velor.core.router.navkey.settings.SyncNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import app.velor.core.router.navstack.LocalTabRequests
import app.velor.core.router.navstack.TabRequests
import app.velor.core.router.navstack.rememberNavGraphBackStack
import app.velor.core.ui.notification.NotificationPermissionStatus
import app.velor.core.ui.notification.rememberNotificationPermission
import app.velor.core.ui.util.UiEventsObserver
import app.velor.shared.presentation.ui.main.viewmodel.MainIntent
import app.velor.shared.presentation.ui.main.viewmodel.MainUiEvent
import app.velor.shared.presentation.ui.main.viewmodel.MainUiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.koin.compose.koinInject

@Composable
internal fun MainScreen(
    uiState: MainUiState,
    uiEvent: Flow<MainUiEvent> = emptyFlow(),
    onExecuteIntent: (MainIntent) -> Unit = {},
) {
    if (!uiState.themeResolved) return
    VelorTheme(
        theme = uiState.appTheme.theme,
    ) {
        Navigation(
            uiState = uiState,
            uiEvent = uiEvent,
            onExecuteIntent = onExecuteIntent,
        )
    }
}

@Composable
private fun Navigation(
    uiState: MainUiState,
    uiEvent: Flow<MainUiEvent>,
    onExecuteIntent: (MainIntent) -> Unit,
) {
    val firstNavKey = uiState.firstNavKey ?: return
    val navBackStack = rememberNavGraphBackStack(uiState.navGraphs, firstNavKey)
    val toastCenter = koinInject<ToastCenter>()
    val reduceMotion = LocalReduceMotion.current
    val transitions = remember(reduceMotion) { if (reduceMotion) noNavTransitions() else platformNavTransitions() }
    val sceneStrategies = remember { listOf(SheetSceneStrategy<NavKey>()) }
    val tabRequests = remember { TabRequests() }
    CompositionLocalProvider(
        LocalMainNavBackStack provides navBackStack,
        LocalTabRequests provides tabRequests,
    ) {
        WindowSizeProvider {
            PrivacyProvider(hidden = uiState.hideValues) {
                ToastProvider(center = toastCenter) {
                    NavDisplay(
                        modifier = Modifier.dismissKeyboardOnOutsideTouch(),
                        backStack = navBackStack,
                        entryDecorators = listOf(
                            rememberSaveableStateHolderNavEntryDecorator(),
                            rememberViewModelStoreNavEntryDecorator(),
                            rememberOpaqueNavEntryDecorator(),
                        ),
                        sceneStrategies = sceneStrategies,
                        transitionSpec = transitions.forward,
                        popTransitionSpec = transitions.pop,
                        predictivePopTransitionSpec = transitions.predictivePop,
                        entryProvider = entryProvider {
                            uiState.navGraphs.forEach { navGraph ->
                                navGraph.run { registerEntries() }
                            }
                        }
                    )
                }
            }
        }
    }
    UiEventsHandler(uiEvent = uiEvent, navBackStack = navBackStack, tabRequests = tabRequests)
    SyncScreenVisibilityHandler(navBackStack = navBackStack, onExecuteIntent = onExecuteIntent)
    NotificationPermissionHandler(onExecuteIntent = onExecuteIntent)
    OngoingWorkVisibilityHandler(navBackStack = navBackStack, onExecuteIntent = onExecuteIntent)
}

@Composable
private fun NotificationPermissionHandler(onExecuteIntent: (MainIntent) -> Unit) {
    val status = rememberNotificationPermission().status
    var previous by rememberSaveable { mutableStateOf<NotificationPermissionStatus?>(null) }
    LaunchedEffect(status) {
        if (status == null) return@LaunchedEffect
        val granted = status == NotificationPermissionStatus.GRANTED
        if (granted && previous != null && previous != status) onExecuteIntent(MainIntent.NotificationsGranted)
        previous = status
    }
}

@Composable
private fun OngoingWorkVisibilityHandler(
    navBackStack: NavBackStack<NavKey>,
    onExecuteIntent: (MainIntent) -> Unit,
) {
    LaunchedEffect(navBackStack) {
        snapshotFlow { navBackStack.any { it is OngoingWorkNavKey } }
            .collect { onExecuteIntent(MainIntent.OngoingWorkVisibilityChanged(it)) }
    }
}

@Composable
private fun SyncScreenVisibilityHandler(
    navBackStack: NavBackStack<NavKey>,
    onExecuteIntent: (MainIntent) -> Unit,
) {
    LaunchedEffect(navBackStack) {
        snapshotFlow { navBackStack.lastOrNull() == SyncNavKey }
            .collect { onExecuteIntent(MainIntent.SyncScreenVisibilityChanged(it)) }
    }
}

@Composable
private fun UiEventsHandler(
    uiEvent: Flow<MainUiEvent>,
    navBackStack: NavBackStack<NavKey>,
    tabRequests: TabRequests,
) {
    UiEventsObserver(uiEvent) {
        when (it) {
            is MainUiEvent.NavigateTo -> navBackStack.navigateTo(it.navigationModel)
            is MainUiEvent.Resume -> navBackStack.resumeAt(it.navKey)
            is MainUiEvent.OpenAboveRoot -> if (it.navKey != null && navBackStack.size > 1) {
                navBackStack.showOnTop(it.navKey)
            } else {
                tabRequests.request(it.slot)
                navBackStack.showAboveRoot(it.navKey)
            }
        }
    }
}

@Composable
@Preview
private fun Preview() {
    VelorTheme {
        MainScreen(uiState = MainUiState(themeResolved = true))
    }
}
