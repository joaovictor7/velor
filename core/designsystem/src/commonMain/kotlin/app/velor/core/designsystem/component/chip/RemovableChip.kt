package app.velor.core.designsystem.component.chip

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_close
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource

private val chipHeight = VelorTheme.sizing.controlSm

/** A filter that is on: tapping it takes it off. [removeLabel] is what a screen reader says for the whole chip. */
@Composable
fun RemovableChip(
    modifier: Modifier = Modifier,
    text: String,
    removeLabel: String,
    onRemove: () -> Unit,
) {
    val shape = RoundedCornerShape(VelorTheme.radius.full)
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = chipHeight)
            .clip(shape)
            .background(VelorTheme.colors.surface2, shape)
            .clickable(role = Role.Button, onClick = onRemove)
            .clearAndSetSemantics { contentDescription = removeLabel }
            .padding(start = VelorTheme.spacing.sm, end = VelorTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
    ) {
        Text(text = text, variant = TextVariant.Label, maxLines = 1)
        Icon(
            modifier = Modifier.size(VelorTheme.sizing.iconSm),
            painter = painterResource(Res.drawable.ic_close),
            contentDescription = null,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Row(modifier = Modifier.padding(VelorTheme.spacing.md), horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            RemovableChip(text = "Só confirmados", removeLabel = "Remove filter", onRemove = { })
            RemovableChip(text = "Inter", removeLabel = "Remove filter", onRemove = { })
        }
    }
}
