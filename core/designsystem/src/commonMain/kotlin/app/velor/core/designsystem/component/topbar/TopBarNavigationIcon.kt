package app.velor.core.designsystem.component.topbar

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import app.velor.core.designsystem.component.button.BackButton
import app.velor.core.designsystem.component.topbar.enums.TopBarAction
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun TopBarNavigationIcon(
    showBackButton: Boolean,
    onClickBack: (() -> Unit)?,
    navigationAction: TopBarAction? = null,
    onClickNavigationAction: (() -> Unit)? = null,
) {
    when {
        navigationAction != null -> {
            IconButton(onClick = { onClickNavigationAction?.invoke() }) {
                Icon(
                    painter = painterResource(navigationAction.iconId),
                    contentDescription = null
                )
            }
        }
        showBackButton && onClickBack != null -> {
            BackButton(onClick = onClickBack)
        }
    }
}

@Composable
@Preview
private fun Preview() {
    VelorTheme {
        TopBarNavigationIcon(showBackButton = false, onClickBack = {}, navigationAction = TopBarAction.MENU)
    }
}