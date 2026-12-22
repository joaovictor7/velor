package app.velor.core.designsystem.component.header

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_chevron_left
import app.velor.core.designsystem.resources.ic_edit
import app.velor.core.designsystem.resources.toolbar_back_button_content_description
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Header of a detail screen: a small title, so the name of the item below it is what stands out. */
@Composable
fun DetailHeader(
    modifier: Modifier = Modifier,
    title: String,
    onBack: () -> Unit,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    CenteredHeader(
        modifier = modifier,
        title = title,
        titleVariant = TextVariant.Kicker,
        exitIcon = Res.drawable.ic_chevron_left,
        exitDescription = stringResource(Res.string.toolbar_back_button_content_description),
        onExit = onBack,
        actions = actions,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            DetailHeader(
                title = "Categoria · Dezembro",
                onBack = { },
                actions = {
                    IconButton(onClick = { }) {
                        Icon(painter = painterResource(Res.drawable.ic_edit), contentDescription = null)
                    }
                },
            )
            DetailHeader(title = "Conta", onBack = { })
        }
    }
}
