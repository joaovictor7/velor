package app.velor.core.designsystem.component.header

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.bottom_sheet_close
import app.velor.core.designsystem.resources.ic_close
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

/** Header of a form: it closes, instead of going back, because leaving it drops what was typed. */
@Composable
fun FormHeader(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String? = null,
    onClose: () -> Unit,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    CenteredHeader(
        modifier = modifier,
        title = title,
        subtitle = subtitle,
        titleVariant = TextVariant.Title,
        shrinkTitle = true,
        exitIcon = Res.drawable.ic_close,
        exitDescription = stringResource(Res.string.bottom_sheet_close),
        onExit = onClose,
        actions = actions,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            FormHeader(
                title = "Editar conta",
                onClose = { },
                actions = { Button(text = "Salvar", variant = ButtonVariant.Ghost, onClick = { }) },
            )
            FormHeader(title = "Nova conta", onClose = { })
            FormHeader(title = "Parcela 5 de 5", subtitle = "Só esta", onClose = { })
        }
    }
}
