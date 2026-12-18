package app.velor.core.designsystem.component.topbar.util

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import app.velor.core.designsystem.component.topbar.enums.TopBarAction
import org.jetbrains.compose.resources.painterResource

internal fun getTopBarTitle(title: String): @Composable () -> Unit = {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge
    )
}

internal fun getTopBarActions(
    actions: List<TopBarAction>?,
    onClickAction: ((TopBarAction) -> Unit)?
): @Composable RowScope.() -> Unit = {
    actions?.forEach {
        IconButton(onClick = { onClickAction?.invoke(it) }) {
            Icon(
                painter = painterResource(it.iconId),
                contentDescription = null
            )
        }
    }
}