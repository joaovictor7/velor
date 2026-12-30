package app.velor.core.designsystem.component.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.badge.AttentionDotBox
import app.velor.core.designsystem.component.badge.unsentState
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.icontile.IconTile
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.switches.Switch
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.resources.ic_flow_income
import app.velor.core.designsystem.resources.ic_invoice
import app.velor.core.designsystem.resources.ic_lock
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private val rowMinHeight = VelorTheme.sizing.controlLg
private val rowVerticalPadding = VelorTheme.spacing.sm

@Composable
fun ListRow(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    icon: DrawableResource? = null,
    subtitleColor: Color = Color.Unspecified,
    attention: Boolean = false,
    attentionColor: Color = VelorTheme.colors.expense,
    attentionDescription: String? = null,
    unsent: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onClick != null) {
                        Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                    } else {
                        Modifier
                    },
                )
                .attentionState(attentionDescription.takeIf { attention })
                .unsentState(unsent)
                .alpha(if (enabled) 1f else VelorTheme.opacity.disabled)
                .defaultMinSize(minHeight = rowMinHeight)
                .padding(vertical = rowVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            if (leading != null) {
                Box(modifier = Modifier.clearAndSetSemantics { }) { leading() }
            } else if (icon != null) {
                AttentionDotBox(visible = attention, color = attentionColor) { IconTile(icon = icon) }
            }
            RowText(
                modifier = Modifier.weight(1f),
                title = title,
                subtitle = subtitle,
                subtitleColor = subtitleColor,
            )
            trailing?.invoke()
        }
        Divider()
    }
}

private fun Modifier.attentionState(description: String?): Modifier =
    if (description == null) this else semantics(mergeDescendants = true) { stateDescription = description }

@Composable
fun SwitchRow(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    icon: DrawableResource? = null,
    divider: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
                .defaultMinSize(minHeight = rowMinHeight)
                .padding(vertical = rowVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            if (icon != null) IconTile(icon = icon)
            RowText(modifier = Modifier.weight(1f), title = title, subtitle = subtitle)
            Switch(
                modifier = Modifier.clearAndSetSemantics { },
                checked = checked,
                enabled = enabled,
                onCheckedChange = onCheckedChange,
            )
        }
        if (divider) Divider()
    }
}

@Composable
private fun RowText(
    modifier: Modifier,
    title: String,
    subtitle: String?,
    subtitleColor: Color = Color.Unspecified,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
        Text(text = title, variant = TextVariant.BodyMedium)
        if (subtitle != null) {
            Text(
                text = subtitle,
                variant = TextVariant.Caption,
                color = if (subtitleColor == Color.Unspecified) VelorTheme.colors.muted else subtitleColor,
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            ListRow(
                title = "Categorias",
                icon = Res.drawable.ic_lock,
                onClick = { },
                trailing = { Text(text = "13", variant = TextVariant.MonoCaption) },
            )
            ListRow(
                title = "Fechamento da fatura",
                subtitle = "Opcional. Hoje as parcelas contam no dia 1.",
                icon = Res.drawable.ic_invoice,
                onClick = { },
                trailing = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                    ) {
                        Text(text = "Dia 25", variant = TextVariant.AmountSmall)
                        Icon(
                            modifier = Modifier.size(VelorTheme.sizing.iconMd),
                            painter = painterResource(Res.drawable.ic_chevron_right),
                            contentDescription = null,
                            tint = VelorTheme.colors.muted,
                        )
                    }
                },
            )
            ListRow(
                title = "Salário",
                subtitle = "Previsto para 15/12 · R$ 5.200,00",
                icon = Res.drawable.ic_flow_income,
                attention = true,
                attentionColor = VelorTheme.colors.accent,
                attentionDescription = "não lida",
                onClick = { },
            )
            ListRow(title = "Inter", subtitle = "077", leading = { Sigla(text = "IN") }, onClick = { })
            SwitchRow(
                title = "Modo privacidade",
                subtitle = "Esconde os valores em todas as telas.",
                checked = true,
                divider = false,
                onCheckedChange = { },
            )
        }
    }
}
