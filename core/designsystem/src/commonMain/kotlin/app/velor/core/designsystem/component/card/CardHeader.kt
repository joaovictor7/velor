package app.velor.core.designsystem.component.card

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme

private val headerGap = 10.dp
private val headerBottomPadding = 12.dp
private val titleFontSize = 17.sp

@Composable
fun CardHeader(
    modifier: Modifier = Modifier,
    title: String,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(bottom = headerBottomPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(headerGap),
    ) {
        MaterialText(
            modifier = Modifier.weight(1f),
            text = title,
            style = VelorTheme.typography.title.copy(fontSize = titleFontSize, letterSpacing = (-0.01).em),
            color = VelorTheme.colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        trailing?.invoke(this)
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Row(modifier = Modifier.padding(VelorTheme.spacing.semiLarge)) {
            CardHeader(title = "A pagar") { Text(text = "Ver todas", variant = TextVariant.BodySmall) }
        }
    }
}
