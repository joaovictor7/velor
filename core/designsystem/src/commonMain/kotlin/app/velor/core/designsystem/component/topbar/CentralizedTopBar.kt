package app.velor.core.designsystem.component.topbar

import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.topbar.enums.TopBarAction
import app.velor.core.designsystem.component.topbar.enums.TopBarColor
import app.velor.core.designsystem.component.topbar.enums.TopBarColor.Companion.getColor
import app.velor.core.designsystem.component.topbar.util.getTopBarActions
import app.velor.core.designsystem.component.topbar.util.getTopBarTitle
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.toolbar_back_button_content_description
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun CentralizedTopBar(
    titleId: StringResource,
    color: TopBarColor = TopBarColor.SURFACE,
    onClickBack: (() -> Unit)? = null,
    showBackButton: Boolean = true,
    navigationAction: TopBarAction? = null,
    onClickNavigationAction: (() -> Unit)? = null,
    actionIcons: List<TopBarAction>? = null,
    onClickAction: ((TopBarAction) -> Unit)? = null
) {
    CentralizedTopBar(
        title = stringResource(titleId),
        color = color,
        onClickBack = onClickBack,
        showBackButton = showBackButton,
        navigationAction = navigationAction,
        onClickNavigationAction = onClickNavigationAction,
        actionIcons = actionIcons,
        onClickAction = onClickAction
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun CentralizedTopBar(
    title: String,
    color: TopBarColor = TopBarColor.SURFACE,
    onClickBack: (() -> Unit)? = null,
    showBackButton: Boolean = true,
    navigationAction: TopBarAction? = null,
    onClickNavigationAction: (() -> Unit)? = null,
    actionIcons: List<TopBarAction>? = null,
    onClickAction: ((TopBarAction) -> Unit)? = null
) {
    CenterAlignedTopAppBar(
        navigationIcon = {
            TopBarNavigationIcon(
                onClickBack = onClickBack,
                showBackButton = showBackButton,
                navigationAction = navigationAction,
                onClickNavigationAction = onClickNavigationAction
            )
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = color.getColor()),
        actions = getTopBarActions(actionIcons, onClickAction),
        title = getTopBarTitle(title)
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        CentralizedTopBar(titleId = Res.string.toolbar_back_button_content_description)
    }
}