package app.velor.core.designsystem.component.scaffold

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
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
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.navigation.NavBar
import app.velor.core.designsystem.component.navigation.NavBarCenterButton
import app.velor.core.designsystem.component.navigation.NavBarItem
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.toast.ToastHost
import app.velor.core.designsystem.component.toast.ToastState
import app.velor.core.designsystem.component.toast.rememberToastState
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_nav_accounts
import app.velor.core.designsystem.resources.ic_nav_analytics
import app.velor.core.designsystem.resources.ic_nav_home
import app.velor.core.designsystem.resources.ic_nav_ledger
import app.velor.core.designsystem.theme.VelorTheme

@Composable
fun AppScaffold(
    modifier: Modifier = Modifier,
    topBar: (@Composable () -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    toastState: ToastState? = null,
    content: @Composable () -> Unit,
) {
    val topAndSides = WindowInsetsSides.Horizontal + WindowInsetsSides.Top
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VelorTheme.colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(topAndSides))
            .then(if (bottomBar == null) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier),
    ) {
        topBar?.invoke()
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            content()
            if (toastState != null) {
                ToastHost(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(VelorTheme.spacing.semiLarge),
                    state = toastState,
                )
            }
        }
        bottomBar?.invoke()
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        val toast = rememberToastState()
        AppScaffold(
            topBar = { ScreenHeader(modifier = Modifier.padding(VelorTheme.spacing.semiLarge), title = "Início") },
            bottomBar = {
                NavBar(
                    items = listOf(
                        NavBarItem(Res.drawable.ic_nav_home, "Início", selected = true) { },
                        NavBarItem(Res.drawable.ic_nav_ledger, "Extrato", selected = false) { },
                        NavBarItem(Res.drawable.ic_nav_analytics, "Análises", selected = false) { },
                        NavBarItem(Res.drawable.ic_nav_accounts, "Contas", selected = false) { },
                    ),
                    center = { NavBarCenterButton(contentDescription = "Lançar") { toast.show("Lançar") } },
                )
            },
            toastState = toast,
        ) {
            Text(modifier = Modifier.padding(VelorTheme.spacing.semiLarge), text = "Conteúdo")
        }
    }
}
