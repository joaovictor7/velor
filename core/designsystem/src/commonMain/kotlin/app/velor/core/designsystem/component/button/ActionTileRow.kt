package app.velor.core.designsystem.component.button

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_add
import app.velor.core.designsystem.resources.ic_adjust
import app.velor.core.designsystem.resources.ic_transfer
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private const val DISABLED_ALPHA = 0.4f
private const val MAX_LINES = 2
private val tileGap = VelorTheme.spacing.xs
private val iconSize = VelorTheme.sizing.iconMd

class ActionTileItem(
    val text: String,
    val icon: DrawableResource,
    val primary: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/** The few main actions of a detail screen on one line, icon over text, all with the same size. */
@Composable
fun ActionTileRow(
    modifier: Modifier = Modifier,
    items: List<ActionTileItem>,
) {
    Row(
        modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(tileGap),
    ) {
        items.forEach { ActionTile(modifier = Modifier.weight(1f).fillMaxHeight(), item = it) }
    }
}

@Composable
private fun ActionTile(modifier: Modifier, item: ActionTileItem) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    val content = if (item.primary) colors.onPrimary else colors.ink
    Column(
        modifier = modifier
            .alpha(if (item.enabled) 1f else DISABLED_ALPHA)
            .clip(shape)
            .background(if (item.primary) colors.primary else colors.surface2)
            .pointerInteraction(shape = shape, enabled = item.enabled)
            .clickable(enabled = item.enabled, role = Role.Button, onClick = item.onClick)
            .padding(horizontal = VelorTheme.spacing.xxs, vertical = VelorTheme.spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs, Alignment.CenterVertically),
    ) {
        Icon(
            modifier = Modifier.size(iconSize),
            painter = painterResource(item.icon),
            contentDescription = null,
            tint = content,
        )
        Text(
            text = item.text,
            variant = TextVariant.Label,
            color = content,
            textAlign = TextAlign.Center,
            maxLines = MAX_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    val launch = ActionTileItem(text = "Lançar", icon = Res.drawable.ic_add, primary = true, onClick = { })
    val transfer = ActionTileItem(text = "Transferir", icon = Res.drawable.ic_transfer, onClick = { })
    val adjust = ActionTileItem(text = "Ajustar saldo", icon = Res.drawable.ic_adjust, enabled = false, onClick = { })
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
        ) {
            ActionTileRow(items = listOf(launch, transfer, adjust))
            ActionTileRow(items = listOf(launch, adjust))
        }
    }
}
