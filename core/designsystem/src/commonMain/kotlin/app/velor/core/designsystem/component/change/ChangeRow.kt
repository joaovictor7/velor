package app.velor.core.designsystem.component.change

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.delta.DeltaLabel
import app.velor.core.designsystem.component.chart.enums.DeltaTrend
import app.velor.core.designsystem.component.icontile.IconTile
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_tag
import app.velor.core.designsystem.theme.VelorTheme

/**
 * Line of the "what changed" list: [icon] in a small tile, the [name], an optional [reason] and the [delta] with a
 * triangle. [delta] is a money value, hidden with the others. [description] replaces what a screen reader says, so the
 * caller leaves values out of it while they are hidden.
 */
@Composable
fun ChangeRow(
    modifier: Modifier = Modifier,
    name: String,
    delta: String,
    trend: DeltaTrend,
    icon: (@Composable () -> Unit)? = null,
    reason: String? = null,
    description: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface2, shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .then(
                if (description == null) {
                    Modifier
                } else {
                    Modifier.clearAndSetSemantics { contentDescription = description }
                },
            )
            .padding(VelorTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(VelorTheme.sizing.controlXs)
                    .background(colors.surface, RoundedCornerShape(VelorTheme.radius.small)),
                contentAlignment = Alignment.Center,
            ) {
                icon()
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
            Text(text = name, variant = TextVariant.BodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (reason != null) {
                Text(text = reason, variant = TextVariant.Caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        DeltaLabel(text = delta, trend = trend, sensitive = true, coloredText = false)
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            ChangeRow(
                name = "Moradia",
                delta = "R$ 420,00",
                trend = DeltaTrend.Up,
                reason = "IPTU 5/5",
                icon = { IconTile(icon = Res.drawable.ic_tag) },
                onClick = { },
            )
            ChangeRow(name = "Lazer", delta = "R$ 180,00", trend = DeltaTrend.Down)
        }
    }
}
