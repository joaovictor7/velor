package app.velor.core.designsystem.component.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.sp
import app.velor.core.designsystem.component.badge.AttentionDotBox
import app.velor.core.designsystem.component.kbd.Kbd
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_nav_home
import app.velor.core.designsystem.resources.ic_nav_ledger
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private val itemHeight = VelorTheme.sizing.controlSm
private val itemHorizontalPadding = VelorTheme.spacing.sm
private val itemGap = VelorTheme.spacing.sm
private val itemIconSize = VelorTheme.sizing.iconMd
private val labelFontSize = 15.sp

@Composable
fun NavItem(
    modifier: Modifier = Modifier,
    icon: DrawableResource,
    label: String,
    selected: Boolean = false,
    shortcut: String? = null,
    compact: Boolean = false,
    role: Role = Role.Tab,
    attention: Boolean = false,
    attentionLabel: String? = null,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.medium)
    val contentColor = if (selected) colors.ink else colors.muted
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(itemHeight)
            .clip(shape)
            .background(if (selected) colors.surface2 else Color.Transparent)
            .pointerInteraction(shape = shape)
            .selectable(selected = selected, role = role, onClick = onClick)
            .padding(horizontal = itemHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (compact) Arrangement.Center else Arrangement.spacedBy(itemGap),
    ) {
        AttentionDotBox(visible = attention, description = attentionLabel.takeIf { compact }) {
            Icon(
                modifier = Modifier.size(itemIconSize),
                painter = painterResource(icon),
                contentDescription = if (compact) label else null,
                tint = contentColor,
            )
        }
        if (!compact) {
            MaterialText(
                modifier = Modifier.weight(1f).semantics {
                    if (attention && attentionLabel != null) contentDescription = attentionLabel
                },
                text = label,
                style = VelorTheme.typography.body.copy(
                    fontSize = labelFontSize,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = contentColor,
                maxLines = 1,
            )
            if (shortcut != null) Kbd(text = shortcut)
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            NavItem(icon = Res.drawable.ic_nav_home, label = "Início", selected = true, shortcut = "1") { }
            NavItem(icon = Res.drawable.ic_nav_ledger, label = "Extrato", shortcut = "2") { }
            NavItem(icon = Res.drawable.ic_nav_ledger, label = "Extrato", compact = true) { }
        }
    }
}
