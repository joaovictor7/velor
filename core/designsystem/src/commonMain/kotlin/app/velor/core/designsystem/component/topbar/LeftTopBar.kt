package app.velor.core.designsystem.component.topbar

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.topbar.enums.TopBarAction
import app.velor.core.designsystem.component.topbar.util.getTopBarActions
import app.velor.core.designsystem.component.topbar.util.getTopBarTitle
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.toolbar_back_button_content_description
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun LeftTopBar(
    titleId: StringResource,
    onClickBack: (() -> Unit)? = null,
    showBackButton: Boolean = true,
    navigationAction: TopBarAction? = null,
    onClickNavigationAction: (() -> Unit)? = null,
    actionIcons: List<TopBarAction>? = null,
    onClickAction: ((TopBarAction) -> Unit)? = null
) {
    TopAppBar(
        navigationIcon = {
            TopBarNavigationIcon(
                onClickBack = onClickBack,
                showBackButton = showBackButton,
                navigationAction = navigationAction,
                onClickNavigationAction = onClickNavigationAction
            )
        },
        actions = getTopBarActions(actionIcons, onClickAction),
        title = getTopBarTitle(stringResource(titleId))
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        LeftTopBar(titleId = Res.string.toolbar_back_button_content_description)
    }
}