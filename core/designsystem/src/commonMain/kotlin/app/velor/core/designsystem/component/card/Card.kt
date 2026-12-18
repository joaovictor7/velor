package app.velor.core.designsystem.component.card

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.theme.VelorTheme

private val cardHorizontalPadding = 22.dp
private val cardVerticalPadding = 20.dp

/** Surface container with a hairline border. When [onClick] is set, the card reacts to hover and focus. */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.card)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface, shape)
            .then(if (onClick != null) Modifier.pointerInteraction(shape = shape) else Modifier)
            .border(VelorTheme.stroke.hairline, colors.line, shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = cardHorizontalPadding, vertical = cardVerticalPadding),
        content = content,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.semiLarge),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.semiLarge),
        ) {
            Card {
                CardHeader(title = "A pagar")
                Text(text = "Conteúdo do cartão")
            }
            Card(onClick = { }) {
                CardHeader(title = "Contas") { Text(text = "Ver todas", variant = TextVariant.BodySmall) }
                Text(text = "Cartão clicável")
            }
        }
    }
}
