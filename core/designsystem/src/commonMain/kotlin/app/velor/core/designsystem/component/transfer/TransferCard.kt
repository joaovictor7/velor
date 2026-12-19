package app.velor.core.designsystem.component.transfer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.flow.color
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_arrow_forward
import app.velor.core.designsystem.resources.transfer_balance_today
import app.velor.core.designsystem.resources.transfer_from
import app.velor.core.designsystem.resources.transfer_to
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.HIDDEN_AMOUNT
import app.velor.core.designsystem.util.formatBrl
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

class TransferSide(
    val name: String,
    val sigla: String,
    val logoUrl: String? = null,
    val balanceCents: Long,
    val balanceAfterCents: Long,
)

/**
 * The two accounts of a transfer side by side with an arrow between them. Each card shows the account, its balance
 * today and the balance after the transfer, in the error colour when it would go negative; the amounts follow the
 * privacy setting. Each card opens the account picker.
 */
@Composable
fun TransferCard(
    modifier: Modifier = Modifier,
    from: TransferSide,
    to: TransferSide,
    onFromClick: () -> Unit,
    onToClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.lg),
        ) {
            SideCard(
                modifier = Modifier.weight(1f),
                role = stringResource(Res.string.transfer_from),
                side = from,
                onClick = onFromClick,
            )
            SideCard(
                modifier = Modifier.weight(1f),
                role = stringResource(Res.string.transfer_to),
                side = to,
                onClick = onToClick,
            )
        }
        Box(
            modifier = Modifier
                .background(colors.bg, CircleShape)
                .padding(VelorTheme.spacing.xxs)
                .size(VelorTheme.sizing.controlXs)
                .background(FlowType.Transfer.color(), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                modifier = Modifier.size(VelorTheme.sizing.iconMd),
                painter = painterResource(Res.drawable.ic_arrow_forward),
                contentDescription = null,
                tint = colors.onFlow,
            )
        }
    }
}

@Composable
private fun SideCard(modifier: Modifier, role: String, side: TransferSide, onClick: () -> Unit) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    val hidden = LocalPrivacy.current
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surface, shape)
            .pointerInteraction(shape = shape)
            .border(VelorTheme.stroke.hairline, colors.line, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(VelorTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            Sigla(text = side.sigla, size = SiglaSize.Small, imageUrl = side.logoUrl)
            Column(modifier = Modifier.weight(1f)) {
                Text(text = role, variant = TextVariant.Caption)
                Text(
                    text = side.name,
                    variant = TextVariant.BodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Column {
            Text(
                text = stringResource(
                    Res.string.transfer_balance_today,
                    if (hidden) HIDDEN_AMOUNT else formatBrl(side.balanceCents),
                ),
                variant = TextVariant.MonoCaption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            MoneyText(
                cents = side.balanceAfterCents,
                variant = TextVariant.AmountSmall,
                color = if (side.balanceAfterCents < 0) colors.expense else colors.ink,
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        TransferCard(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            from = TransferSide("Nubank", "nu", null, balanceCents = 120000, balanceAfterCents = 70000),
            to = TransferSide("Inter", "in", null, balanceCents = -5000, balanceAfterCents = 45000),
            onFromClick = {},
            onToClick = {},
        )
    }
}
