package app.velor.core.designsystem.component.choice

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.theme.VelorTheme

/**
 * Selectable card for one option among a few, with a title, a short text and optional [content] below. Put the cards
 * of one choice inside a `selectableGroup`.
 */
@Composable
fun ChoiceCard(
    modifier: Modifier = Modifier,
    title: String,
    text: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface, shape)
            .pointerInteraction(shape = shape)
            .border(VelorTheme.stroke.regular, if (selected) colors.primary else colors.line, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(VelorTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
                Text(text = title, variant = TextVariant.Subtitle)
                if (text != null) Text(text = text, variant = TextVariant.BodySmall)
            }
            RadioMark(selected = selected)
        }
        content?.invoke(this)
    }
}

@Composable
internal fun RadioMark(selected: Boolean) {
    val colors = VelorTheme.colors
    Box(
        modifier = Modifier
            .size(VelorTheme.sizing.iconLg)
            .border(VelorTheme.stroke.regular, if (selected) colors.primary else colors.line, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(VelorTheme.spacing.sm)
                    .background(colors.primary, CircleShape),
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            ChoiceCard(
                title = "Na fatura do cartão",
                text = "Contam quando a fatura fecha.",
                selected = true,
                onClick = {},
            )
            ChoiceCard(title = "Uma a uma", text = "Você marca cada uma.", selected = false, onClick = {})
        }
    }
}
