package app.velor.core.designsystem.component.scaffold

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.header.TopBar
import app.velor.core.designsystem.component.navigation.NavAction
import app.velor.core.designsystem.component.navigation.NavActionOption
import app.velor.core.designsystem.component.navigation.NavBar
import app.velor.core.designsystem.component.navigation.NavBarCenterButton
import app.velor.core.designsystem.component.navigation.NavBarItem
import app.velor.core.designsystem.component.navigation.NavRail
import app.velor.core.designsystem.component.navigation.SideNav
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.toast.ToastHost
import app.velor.core.designsystem.component.toast.ToastState
import app.velor.core.designsystem.component.toast.rememberToastState
import app.velor.core.designsystem.composition.LocalToastState
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_nav_accounts
import app.velor.core.designsystem.resources.ic_nav_analytics
import app.velor.core.designsystem.resources.ic_nav_home
import app.velor.core.designsystem.resources.ic_nav_ledger
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowSizeProvider
import app.velor.core.designsystem.window.WindowWidthClass

private val toastPadding = VelorTheme.spacing.lg

/**
 * When [destinations] are given, the navigation adapts to the [WindowWidthClass] provided by [WindowSizeProvider]:
 * bottom bar (Compact), rail (Medium) or side panel (Expanded); the [primaryAction] button only appears when given.
 * Without destinations, [bottomBar] is used. [navFooter] fills the bottom of the rail and the side panel and
 * receives whether the rail is compact. [toastState] defaults to the app-wide one.
 */
@Composable
fun AppScaffold(
    modifier: Modifier = Modifier,
    topBar: (@Composable () -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    destinations: List<NavBarItem>? = null,
    primaryAction: NavAction? = null,
    navFooter: (@Composable ColumnScope.(compact: Boolean) -> Unit)? = null,
    toastState: ToastState? = LocalToastState.current,
    content: @Composable () -> Unit,
) {
    val widthClass = LocalWindowWidthClass.current
    val adaptive = destinations != null
    val sideNavigation = adaptive && widthClass != WindowWidthClass.Compact
    val resolvedBottomBar: (@Composable () -> Unit)? = when {
        adaptive && !sideNavigation -> {
            {
                NavBar(
                    items = destinations,
                    center = primaryAction?.let { action ->
                        {
                            NavBarCenterButton(
                                contentDescription = action.label,
                                options = action.options,
                            )
                        }
                    },
                )
            }
        }
        adaptive -> null
        else -> bottomBar
    }
    val topAndSides = WindowInsetsSides.Horizontal + WindowInsetsSides.Top
    Row(
        modifier = modifier
            .fillMaxSize()
            .background(VelorTheme.colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(topAndSides))
            .then(
                if (resolvedBottomBar == null) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier,
            ),
    ) {
        if (sideNavigation) {
            if (widthClass == WindowWidthClass.Medium) {
                NavRail(
                    items = destinations,
                    action = primaryAction,
                    footer = navFooter.footerFor(compact = true),
                )
            } else {
                SideNav(
                    items = destinations,
                    action = primaryAction,
                    footer = navFooter.footerFor(compact = false),
                )
            }
        }
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            topBar?.invoke()
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                content()
                if (toastState != null) {
                    ToastHost(
                        modifier = Modifier
                            .align(if (sideNavigation) Alignment.BottomStart else Alignment.BottomCenter)
                            .padding(if (sideNavigation) toastPadding else VelorTheme.spacing.md),
                        state = toastState,
                    )
                }
            }
            resolvedBottomBar?.invoke()
        }
    }
}

private fun (@Composable ColumnScope.(compact: Boolean) -> Unit)?.footerFor(
    compact: Boolean,
): (@Composable ColumnScope.() -> Unit)? {
    val footer = this ?: return null
    return { footer(this, compact) }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        val toast = rememberToastState()
        AppScaffold(
            topBar = { ContentContainer(header = { ScreenHeader(title = "Início") }) },
            bottomBar = {
                NavBar(
                    items = listOf(
                        NavBarItem(Res.drawable.ic_nav_home, "Início", selected = true) { },
                        NavBarItem(Res.drawable.ic_nav_ledger, "Extrato", selected = false) { },
                        NavBarItem(Res.drawable.ic_nav_analytics, "Análises", selected = false) { },
                        NavBarItem(Res.drawable.ic_nav_accounts, "Contas", selected = false) { },
                    ),
                    center = {
                        NavBarCenterButton(
                            contentDescription = "Lançar",
                            options = listOf(NavActionOption(flow = FlowType.Expense) { toast.show("Lançar") }),
                        )
                    },
                )
            },
            toastState = toast,
        ) {
            Text(modifier = Modifier.padding(VelorTheme.spacing.md), text = "Conteúdo")
        }
    }
}

@Composable
@PreviewLightDark
@Preview(name = "Desktop", widthDp = 1280, heightDp = 800)
@Preview(name = "Tablet", widthDp = 1024, heightDp = 768)
@Preview(name = "Phone", widthDp = 390, heightDp = 844)
private fun AdaptivePreview() {
    VelorTheme {
        WindowSizeProvider {
            val toast = rememberToastState()
            AppScaffold(
                topBar = { TopBar(title = "Início") },
                destinations = listOf(
                    NavBarItem(Res.drawable.ic_nav_home, "Início", selected = true, shortcut = "1") { },
                    NavBarItem(Res.drawable.ic_nav_ledger, "Extrato", selected = false, shortcut = "2") { },
                    NavBarItem(Res.drawable.ic_nav_analytics, "Análises", selected = false, shortcut = "3") { },
                    NavBarItem(Res.drawable.ic_nav_accounts, "Contas", selected = false, shortcut = "4") { },
                ),
                primaryAction = NavAction(
                    label = "Novo lançamento",
                    shortcut = "N",
                    options = listOf(FlowType.Expense, FlowType.Income, FlowType.Transfer).map { flow ->
                        NavActionOption(flow = flow) { toast.show("Lançar") }
                    },
                ),
                toastState = toast,
            ) {
                ContentContainer {
                    Text(modifier = Modifier.padding(top = VelorTheme.spacing.md), text = "Conteúdo")
                }
            }
        }
    }
}
