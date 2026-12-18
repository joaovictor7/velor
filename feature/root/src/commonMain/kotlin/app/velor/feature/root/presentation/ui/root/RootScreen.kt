package app.velor.feature.root.presentation.ui.root

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.scaffold.ScreenScaffold
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.router.extension.navigateTo
import app.velor.core.router.navstack.rememberNavGraphBackStack
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.root.navigation.navstack.LocalRootNavBackStack
import app.velor.feature.root.presentation.ui.root.viewmodel.RootIntent
import app.velor.feature.root.presentation.ui.root.viewmodel.RootIntentReceiver
import app.velor.feature.root.presentation.ui.root.viewmodel.RootUiEvent
import app.velor.feature.root.presentation.ui.root.viewmodel.RootUiState
import app.velor.feature.root.resources.Res
import app.velor.feature.root.resources.root_no_features
import app.velor.feature.root.resources.root_sign_out
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun RootScreen(
    uiState: RootUiState,
    uiEvent: Flow<RootUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<RootIntentReceiver>) -> Unit = {},
) {
    ScreenScaffold(
        bottomBar = getBottomBar(uiState, onExecuteIntent),
    ) {
        if (uiState.firstNavKey == null) {
            NoFeatures(onExecuteIntent = onExecuteIntent)
        } else {
            Navigation(
                uiState = uiState,
                uiEvent = uiEvent,
                onExecuteIntent = onExecuteIntent,
            )
        }
    }
}

@Composable
private fun NoFeatures(onExecuteIntent: (Intent<RootIntentReceiver>) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(Res.string.root_no_features),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        Button(
            modifier = Modifier.fillMaxWidth().padding(VelorTheme.spacing.semiLarge),
            text = stringResource(Res.string.root_sign_out),
            variant = ButtonVariant.Destructive,
            onClick = { onExecuteIntent(RootIntent.SignOut) },
        )
    }
}

@Composable
private fun Navigation(
    uiState: RootUiState,
    uiEvent: Flow<RootUiEvent>,
    onExecuteIntent: (Intent<RootIntentReceiver>) -> Unit
) {
    if (uiState.firstNavKey == null) return
    val rootBackStack = rememberNavGraphBackStack(uiState.navGraphs, uiState.firstNavKey)
    CompositionLocalProvider(LocalRootNavBackStack provides rootBackStack) {
        NavDisplay(
            backStack = rootBackStack,
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                uiState.navGraphs.forEach { navGraph ->
                    navGraph.run { registerEntries() }
                }
            }
        )
    }
    UiEventsHandler(uiEvent = uiEvent, rootBackStack = rootBackStack)
    LaunchedEffectHandler(
        onExecuteIntent = onExecuteIntent,
        rootBackStack = rootBackStack,
    )
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = uiState.isBackEnabled,
        onBackCompleted = { onExecuteIntent(RootIntent.BackHandler) },
    )
}

private fun getBottomBar(
    uiState: RootUiState,
    onExecuteIntent: (Intent<RootIntentReceiver>) -> Unit
) = @Composable {
    if (uiState.bottomNavigationFeatures.isNotEmpty()) {
        NavigationBar {
            uiState.bottomNavigationFeatures.forEach { bottomNavigation ->
                val label = bottomNavigation.feature.textId?.let { stringResource(it) }.orEmpty()
                NavigationBarItem(
                    selected = bottomNavigation.selected,
                    onClick = {
                        onExecuteIntent(RootIntent.NavigateToFeature(bottomNavigation.feature))
                    },
                    label = {
                        Text(text = label, style = MaterialTheme.typography.labelLarge)
                    },
                    icon = {
                        Icon(
                            painter = painterResource(bottomNavigation.feature.iconId),
                            contentDescription = label
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun UiEventsHandler(
    uiEvent: Flow<RootUiEvent>,
    rootBackStack: NavBackStack<NavKey>,
) {
    UiEventsObserver(uiEvent) {
        when (it) {
            is RootUiEvent.NavigateToBottomFeature -> rootBackStack.navigateTo(it.navigationModel)
        }
    }
}

@Composable
private fun LaunchedEffectHandler(
    onExecuteIntent: (Intent<RootIntentReceiver>) -> Unit,
    rootBackStack: NavBackStack<NavKey>,
) {
    LaunchedEffect(rootBackStack.lastOrNull()) {
        onExecuteIntent(RootIntent.CurrentScreenObservable(rootBackStack.lastOrNull()))
    }
}

@Composable
@Preview
private fun Preview() {
    VelorTheme {
        RootScreen(uiState = RootUiState())
    }
}
