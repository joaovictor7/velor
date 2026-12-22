package app.velor.core.designsystem.component.account

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.badge.UnsentBadge
import app.velor.core.designsystem.component.badge.unsentState
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE

private val rowMinHeight = VelorTheme.sizing.controlMd

/** An account in the background, such as an archived one: only the name and the balance, in the muted color. */
@Composable
fun AccountCompactRow(
    modifier: Modifier = Modifier,
    sigla: String,
    logoUrl: String? = null,
    name: String,
    balanceCents: Long,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    outlined: Boolean = false,
    unsent: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(if (outlined) VelorTheme.radius.large else VelorTheme.radius.small)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (outlined) Modifier.border(VelorTheme.stroke.hairline, colors.line, shape) else Modifier)
            .clip(shape)
            .pointerInteraction(shape = shape)
            .clickable(role = Role.Button, onClick = onClick)
            .unsentState(unsent)
            .defaultMinSize(minHeight = rowMinHeight)
            .padding(
                horizontal = if (outlined) VelorTheme.spacing.md else VelorTheme.spacing.xxs,
                vertical = if (outlined) VelorTheme.spacing.sm else VelorTheme.spacing.xs,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        UnsentBadge(unsent = unsent) { Sigla(text = sigla, imageUrl = logoUrl) }
        Text(
            modifier = Modifier.weight(1f),
            text = name,
            variant = TextVariant.BodySmall,
            color = colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        MoneyText(
            cents = balanceCents,
            currencyCode = currencyCode,
            type = MoneyType.Muted,
            variant = TextVariant.MonoCaption,
        )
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
            AccountCompactRow(sigla = "nu", name = "Nubank", balanceCents = 0) {}
            AccountCompactRow(sigla = "c6", name = "C6 Bank", balanceCents = 1240, unsent = true) {}
            AccountCompactRow(sigla = "wi", name = "Wise", balanceCents = 0, currencyCode = "USD", outlined = true) {}
        }
    }
}
