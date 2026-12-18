package app.velor.core.designsystem.component.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.button.enums.ButtonSize
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.bottom_sheet_close
import app.velor.core.designsystem.resources.ic_close
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val panelWidth = VelorTheme.sizing.maxWidthForm
private val horizontalPadding = VelorTheme.spacing.lg
private val headerTopPadding = VelorTheme.spacing.lg
private val contentVerticalPadding = VelorTheme.spacing.lg
private val contentGap = VelorTheme.spacing.lg
private val actionsTopPadding = VelorTheme.spacing.md
private val actionsBottomPadding = VelorTheme.spacing.lg
private val actionsGap = VelorTheme.spacing.sm

/**
 * Non-modal panel for details beside a list. It does not intercept input outside itself;
 * the caller decides when to show it and handles [onClose].
 */
@Composable
fun SidePanel(
    modifier: Modifier = Modifier,
    label: String,
    onClose: () -> Unit,
    actions: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = VelorTheme.colors
    Row(modifier = modifier.width(panelWidth).fillMaxHeight().background(colors.surface)) {
        Box(modifier = Modifier.width(VelorTheme.stroke.hairline).fillMaxHeight().background(colors.line))
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = horizontalPadding, end = horizontalPadding, top = headerTopPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(text = label, variant = TextVariant.Kicker, maxLines = 1)
                IconButton(onClick = onClose) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_close),
                        contentDescription = stringResource(Res.string.bottom_sheet_close),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = horizontalPadding, vertical = contentVerticalPadding),
                verticalArrangement = Arrangement.spacedBy(contentGap),
                content = content,
            )
            if (actions != null) {
                Divider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = horizontalPadding,
                            end = horizontalPadding,
                            top = actionsTopPadding,
                            bottom = actionsBottomPadding,
                        ),
                    verticalArrangement = Arrangement.spacedBy(actionsGap),
                    content = actions,
                )
            }
        }
    }
}

@Composable
@PreviewLightDark
@Preview(name = "Tablet", widthDp = 1024, heightDp = 768)
private fun Preview() {
    VelorTheme {
        Box(modifier = Modifier.fillMaxSize().background(VelorTheme.colors.bg)) {
            SidePanel(
                modifier = Modifier.align(Alignment.CenterEnd),
                label = "Lançamento",
                onClose = { },
                actions = {
                    Button(modifier = Modifier.fillMaxWidth(), text = "Marcar como pago", size = ButtonSize.Large) { }
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        text = "Editar",
                        variant = ButtonVariant.Secondary,
                    ) { }
                },
            ) {
                Text(text = "Mercado Zona Sul", variant = TextVariant.Title)
                Text(text = "Detalhes do lançamento", variant = TextVariant.BodySmall)
            }
        }
    }
}
