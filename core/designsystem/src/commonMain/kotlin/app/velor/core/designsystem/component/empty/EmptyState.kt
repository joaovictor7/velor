package app.velor.core.designsystem.component.empty

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme

private val verticalPadding = 20.dp
private val horizontalPadding = 2.dp

@Composable
fun EmptyState(
    modifier: Modifier = Modifier,
    title: String,
    text: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small),
    ) {
        Text(text = title, variant = TextVariant.Subtitle, textAlign = TextAlign.Center)
        if (text != null) {
            Text(
                text = text,
                variant = TextVariant.BodySmall,
                color = VelorTheme.colors.muted,
                textAlign = TextAlign.Center,
            )
        }
        action?.invoke()
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column {
            EmptyState(title = "Nada lançado hoje.")
            EmptyState(
                title = "Nenhum lançamento em dezembro",
                text = "Toque no + para registrar o primeiro.",
                action = { Button(text = "Lançar", variant = ButtonVariant.Secondary) { } },
            )
        }
    }
}
