package app.velor.core.designsystem.component.topbar

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.topbar.enums.TopBarAction
import app.velor.core.designsystem.component.topbar.util.getTopBarActions
import app.velor.core.designsystem.theme.VelorTheme

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun TopBarWithoutTitle(
    onClickBack: (() -> Unit)? = null,
    showBackButton: Boolean = true,
    navigationAction: TopBarAction? = null,
    onClickNavigationAction: (() -> Unit)? = null,
    actionIcons: List<TopBarAction>? = null,
    onClickAction: ((TopBarAction) -> Unit)? = null
) {
    TopAppBar(
        title = {},
        navigationIcon = {
            TopBarNavigationIcon(
                onClickBack = onClickBack,
                showBackButton = showBackButton,
                navigationAction = navigationAction,
                onClickNavigationAction = onClickNavigationAction
            )
        },
        actions = getTopBarActions(actionIcons, onClickAction),
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        TopBarWithoutTitle()
    }
}