package app.velor.feature.root.presentation.ui.root

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.velor.core.designsystem.component.dialog.ConfirmDialog
import app.velor.core.designsystem.component.navigation.NavAction
import app.velor.core.designsystem.component.navigation.NavBarItem
import app.velor.core.designsystem.component.navigation.NavItem
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.rememberOpaqueNavEntryDecorator
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.core.designsystem.composition.BackInterceptor
import app.velor.core.designsystem.composition.LocalReduceMotion
import app.velor.core.designsystem.composition.LocalToastState
import app.velor.core.designsystem.extension.holdShortcutsFocus
import app.velor.core.designsystem.extension.keyboardShortcuts
import app.velor.core.designsystem.resources.ic_config_filled
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.extension.currentNavKey
import app.velor.core.router.extension.navigateTo
import app.velor.core.router.interfaces.RootFeatureNavGraph
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.root.RootNavKey
import app.velor.core.router.navkey.settings.SettingsNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import app.velor.core.router.navstack.LocalTabRequests
import app.velor.core.router.navstack.LocalTabReselections
import app.velor.core.router.navstack.LocalTabSelector
import app.velor.core.router.navstack.TabSelector
import app.velor.core.router.navstack.TabReselections
import app.velor.core.router.navstack.rememberNavGraphBackStack
import app.velor.core.router.navstack.systemBackStepsWithinScreens
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.root.presentation.state.RootDatabaseState
import app.velor.feature.root.presentation.state.RootTabNavigator
import app.velor.feature.root.presentation.state.RootTabSceneStrategy
import app.velor.feature.root.presentation.ui.root.component.DatabaseOpening
import app.velor.feature.root.presentation.ui.root.component.DatabaseProblem
import app.velor.feature.root.presentation.ui.root.component.icon
import app.velor.feature.root.presentation.ui.root.component.label
import app.velor.feature.root.presentation.ui.root.viewmodel.RootIntent
import app.velor.feature.root.presentation.ui.root.viewmodel.RootIntentReceiver
import app.velor.feature.root.presentation.ui.root.viewmodel.RootUiEvent
import app.velor.feature.root.presentation.ui.root.viewmodel.RootUiState
import app.velor.feature.root.resources.Res
import app.velor.feature.root.resources.root_database_failed_text
import app.velor.feature.root.resources.root_database_failed_title
import app.velor.feature.root.resources.root_database_recover
import app.velor.feature.root.resources.root_database_recover_confirm
import app.velor.feature.root.resources.root_database_recover_confirm_text
import app.velor.feature.root.resources.root_database_recover_confirm_title
import app.velor.feature.root.resources.root_database_recover_failed
import app.velor.feature.root.resources.root_database_restore_offline
import app.velor.feature.root.resources.root_database_unreadable_text
import app.velor.feature.root.resources.root_database_unreadable_title
import app.velor.feature.root.resources.root_launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.ui.resources.Res as UiRes
import app.velor.core.ui.resources.cancel
import app.velor.core.ui.resources.settings
import app.velor.core.ui.resources.settings_attention
import app.velor.core.ui.resources.try_again
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.navigation.NavActionOption
import app.velor.core.router.navkey.transactions.TransactionEntryKind

private val tabShortcutKeys = listOf(Key.One, Key.Two, Key.Three, Key.Four)

private const val LAUNCH_SHORTCUT = "N"
private const val TAB_EXIT_MILLIS = 90
private const val TAB_ENTER_MILLIS = 200

@Composable
internal fun RootScreen(
    uiState: RootUiState,
    uiEvent: Flow<RootUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<RootIntentReceiver>) -> Unit = {},
) {
    val toastState = LocalToastState.current
    LifecycleResumeEffect(Unit) {
        onExecuteIntent(RootIntent.Resumed)
        onPauseOrDispose {}
    }
    val recoverFailedMessage = stringResource(Res.string.root_database_recover_failed)
    val restoreOfflineMessage = stringResource(Res.string.root_database_restore_offline)
    UiEventsObserver(uiEvent) {
        when (it) {
            RootUiEvent.RecoverDatabaseFailed -> toastState?.show(recoverFailedMessage, ToastKind.Error)
            RootUiEvent.RestoreOffline -> toastState?.show(restoreOfflineMessage, ToastKind.Info)
        }
    }
    when (uiState.database) {
        RootDatabaseState.Ready -> RootShell(uiState = uiState, onExecuteIntent = onExecuteIntent)
        RootDatabaseState.Opening -> DatabaseOpening()
        RootDatabaseState.Failed -> DatabaseProblem(
            title = stringResource(Res.string.root_database_failed_title),
            text = stringResource(Res.string.root_database_failed_text),
            actionLabel = stringResource(UiRes.string.try_again),
            onAction = { onExecuteIntent(RootIntent.RetryDatabase) },
            signingOut = uiState.isSigningOut,
            onSignOut = { onExecuteIntent(RootIntent.SignOut) },
        )
        RootDatabaseState.Unreadable -> {
            DatabaseProblem(
                title = stringResource(Res.string.root_database_unreadable_title),
                text = stringResource(Res.string.root_database_unreadable_text),
                actionLabel = stringResource(Res.string.root_database_recover),
                onAction = { onExecuteIntent(RootIntent.RequestRecoverDatabase) },
                signingOut = uiState.isSigningOut,
                onSignOut = { onExecuteIntent(RootIntent.SignOut) },
            )
            if (uiState.recoverConfirmVisible) {
                ConfirmDialog(
                    title = stringResource(Res.string.root_database_recover_confirm_title),
                    text = stringResource(Res.string.root_database_recover_confirm_text),
                    confirmLabel = stringResource(Res.string.root_database_recover_confirm),
                    dismissLabel = stringResource(UiRes.string.cancel),
                    onConfirm = { onExecuteIntent(RootIntent.ConfirmRecoverDatabase) },
                    onDismiss = { onExecuteIntent(RootIntent.DismissRecoverDatabase) },
                )
            }
        }
    }
}

private fun TransactionEntryKind.flowType() = when (this) {
    TransactionEntryKind.EXPENSE -> FlowType.Expense
    TransactionEntryKind.INCOME -> FlowType.Income
    TransactionEntryKind.TRANSFER -> FlowType.Transfer
}

@Composable
private fun RootShell(
    uiState: RootUiState,
    onExecuteIntent: (Intent<RootIntentReceiver>) -> Unit,
) {
    val mainBackStack = LocalMainNavBackStack.current
    val graphs = uiState.navGraphs
    val tabKeys = remember(uiState.tabs) {
        RootTabSlot.entries.map { slot ->
            checkNotNull(uiState.tabs.firstOrNull { it.slot == slot }) { "No feature claims the $slot tab" }.navKey
        }
    }
    val startKey = tabKeys.first()
    val backStack = rememberNavGraphBackStack(graphs, startKey)
    val navigator = remember { RootTabNavigator() }
    val reselections = remember { TabReselections() }
    val tabRequests = LocalTabRequests.current
    LaunchedEffect(tabRequests, tabKeys) {
        tabRequests.pending.filterNotNull().collect { slot ->
            navigator.select(backStack, tabKeys[slot.ordinal])
            tabRequests.consume(slot)
        }
    }
    val selectedKey = backStack.lastOrNull()
    val destinations = RootTabSlot.entries.mapIndexed { index, slot ->
        val key = tabKeys[index]
        NavBarItem(
            icon = slot.icon,
            label = stringResource(slot.label),
            selected = key == selectedKey,
            shortcut = (index + 1).toString(),
        ) {
            if (key == selectedKey) {
                reselections.emit(slot)
            } else {
                navigator.select(backStack, key)
                onExecuteIntent(RootIntent.TabSelected(slot))
            }
        }
    }
    val currentDestinations = rememberUpdatedState(destinations)
    val tabSelector = remember { TabSelector { slot -> currentDestinations.value[slot.ordinal].onClick() } }
    val tabShortcuts = tabShortcutKeys.zip(destinations.map { it.onClick }).toMap()
    val launchLabel = stringResource(Res.string.root_launch)
    val settingsLabel = stringResource(UiRes.string.settings)
    val attentionLabel = stringResource(UiRes.string.settings_attention)
    val launch: (TransactionEntryKind) -> Unit = launch@{ kind ->
        if (mainBackStack.currentNavKey != RootNavKey) return@launch
        val key = graphs.filterIsInstance<RootFeatureNavGraph>()
            .firstNotNullOfOrNull { it.launchNavKey(kind) }
            ?: return@launch
        mainBackStack.navigateTo(NavigationModel(key))
    }
    val launchKinds = uiState.launchKinds
    val launchShortcut = if (TransactionEntryKind.EXPENSE in launchKinds) {
        mapOf(Key.N to { launch(TransactionEntryKind.EXPENSE) })
    } else {
        emptyMap()
    }
    BackInterceptor(
        enabled = navigator.returnsToStartOnBack(
            stack = backStack,
            start = startKey,
            covered = mainBackStack.currentNavKey != RootNavKey,
            stepsWithinScreens = systemBackStepsWithinScreens,
        ),
        onBack = { currentDestinations.value.first().onClick() },
    )
    AppScaffold(
        modifier = Modifier
            .keyboardShortcuts(tabShortcuts + launchShortcut)
            .holdShortcutsFocus(),
        destinations = destinations,
        primaryAction = if (launchKinds.isEmpty()) {
            null
        } else {
            NavAction(
                label = launchLabel,
                shortcut = LAUNCH_SHORTCUT,
                options = launchKinds.map { kind -> NavActionOption(flow = kind.flowType()) { launch(kind) } },
            )
        },
        navFooter = { compact ->
            NavItem(
                icon = DesignSystemRes.drawable.ic_config_filled,
                label = settingsLabel,
                compact = compact,
                role = Role.Button,
                attention = uiState.syncAttention,
                attentionLabel = attentionLabel,
            ) { mainBackStack.navigateTo(NavigationModel(SettingsNavKey)) }
        },
    ) {
        val provider = entryProvider {
            graphs.forEach { graph -> graph.run { registerEntries() } }
        }
        val sceneStrategies = remember { listOf(RootTabSceneStrategy()) }
        val reduceMotion = LocalReduceMotion.current
        val tabTransition = remember(reduceMotion) {
            if (reduceMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                fadeIn(tween(TAB_ENTER_MILLIS, delayMillis = TAB_EXIT_MILLIS)) togetherWith
                    fadeOut(tween(TAB_EXIT_MILLIS))
            }
        }
        CompositionLocalProvider(
            LocalTabReselections provides reselections,
            LocalTabSelector provides tabSelector,
        ) {
            NavDisplay(
                backStack = backStack,
                onBack = {},
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                    rememberOpaqueNavEntryDecorator(),
                ),
                sceneStrategies = sceneStrategies,
                transitionSpec = { tabTransition },
                popTransitionSpec = { tabTransition },
                entryProvider = provider,
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        RootScreen(uiState = RootUiState(database = RootDatabaseState.Opening))
    }
}
