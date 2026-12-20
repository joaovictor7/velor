package app.velor.core.designsystem.component.transfer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.field.FieldError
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
import app.velor.core.designsystem.resources.ic_clock
import app.velor.core.designsystem.resources.ic_nav_accounts
import app.velor.core.designsystem.resources.transfer_balance_today
import app.velor.core.designsystem.resources.transfer_choose_account
import app.velor.core.designsystem.resources.transfer_from
import app.velor.core.designsystem.resources.transfer_to
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.designsystem.util.HIDDEN_AMOUNT
import app.velor.core.designsystem.util.formatMoney
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

class TransferSide(
    val name: String? = null,
    val sigla: String = "",
    val logoUrl: String? = null,
    val balanceCents: Long? = null,
    val balanceAfterCents: Long? = null,
    val error: String? = null,
    val currencyCode: String = DEFAULT_CURRENCY_CODE,
)

/**
 * The two accounts of a transfer side by side with an arrow between them. A side with a null [TransferSide.name] is
 * an account not chosen yet and asks to pick one. Each card shows the balance today and after the transfer, in the
 * error colour when it would go negative, only when they are known; the amounts follow the privacy setting. A
 * [TransferSide.error] outlines the card and is written under it and announced with the card, after its "From" or
 * "To". [pendingNote] marks a transfer that is not effective yet: it is written under the cards (after any error),
 * the balance after turns muted and a screen reader hears the note right after that balance. It needs a balance to
 * show. Each card opens the account picker. The balances of each side are in its [TransferSide.currencyCode].
 */
@Composable
fun TransferCard(
    modifier: Modifier = Modifier,
    from: TransferSide,
    to: TransferSide,
    pendingNote: String? = null,
    onFromClick: () -> Unit,
    onToClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val gap = VelorTheme.spacing.lg
    val hasBalance = listOf(from, to).any { it.balanceCents != null || it.balanceAfterCents != null }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                SideCard(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    role = stringResource(Res.string.transfer_from),
                    side = from,
                    pendingNote = pendingNote,
                    onClick = onFromClick,
                )
                SideCard(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    role = stringResource(Res.string.transfer_to),
                    side = to,
                    pendingNote = pendingNote,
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
        if (from.error != null || to.error != null) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                Box(modifier = Modifier.weight(1f)) { from.error?.let { FieldError(text = it) } }
                Box(modifier = Modifier.weight(1f)) { to.error?.let { FieldError(text = it) } }
            }
        }
        if (pendingNote != null && hasBalance) PendingNote(text = pendingNote)
    }
}

@Composable
private fun SideCard(
    modifier: Modifier,
    role: String,
    side: TransferSide,
    pendingNote: String?,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    val hidden = LocalPrivacy.current
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surface, shape)
            .pointerInteraction(shape = shape)
            .border(VelorTheme.stroke.hairline, if (side.error != null) colors.expense else colors.line, shape)
            .semantics { side.error?.let { error(it) } }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(VelorTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            if (side.name == null) {
                EmptyMark()
            } else {
                Sigla(text = side.sigla, size = SiglaSize.Small, imageUrl = side.logoUrl)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = role, variant = TextVariant.Caption)
                Text(
                    text = side.name ?: stringResource(Res.string.transfer_choose_account),
                    variant = TextVariant.BodyMedium,
                    color = if (side.name == null) colors.muted else colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (side.balanceCents != null || side.balanceAfterCents != null) {
            Column {
                if (side.balanceCents != null) {
                    Text(
                        text = stringResource(
                            Res.string.transfer_balance_today,
                            if (hidden) HIDDEN_AMOUNT else formatMoney(side.balanceCents, side.currencyCode),
                        ),
                        variant = TextVariant.MonoCaption,
                        maxLines = 1,
                        shrinkToFit = true,
                    )
                }
                if (side.balanceAfterCents != null) {
                    MoneyText(
                        cents = side.balanceAfterCents,
                        currencyCode = side.currencyCode,
                        variant = TextVariant.AmountSmall,
                        color = when {
                            side.balanceAfterCents < 0 -> colors.expense
                            pendingNote != null -> colors.muted
                            else -> colors.ink
                        },
                    )
                    if (pendingNote != null) {
                        Spacer(modifier = Modifier.semantics { contentDescription = pendingNote })
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingNote(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            modifier = Modifier.size(VelorTheme.sizing.iconSm),
            painter = painterResource(Res.drawable.ic_clock),
            contentDescription = null,
            tint = VelorTheme.colors.muted,
        )
        Text(text = text, variant = TextVariant.Caption, color = VelorTheme.colors.muted, textAlign = TextAlign.Center)
    }
}

@Composable
private fun EmptyMark() {
    val colors = VelorTheme.colors
    Box(
        modifier = Modifier
            .size(SiglaSize.Small.size)
            .background(colors.surface2, RoundedCornerShape(SiglaSize.Small.radius)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            modifier = Modifier.size(VelorTheme.sizing.iconSm),
            painter = painterResource(Res.drawable.ic_nav_accounts),
            contentDescription = null,
            tint = colors.muted,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.lg),
        ) {
            TransferCard(
                from = TransferSide("Nubank", "nu", null, balanceCents = 120000, balanceAfterCents = 70000),
                to = TransferSide("Inter", "in", null, balanceCents = -5000, balanceAfterCents = 45000),
                onFromClick = {},
                onToClick = {},
            )
            TransferCard(
                from = TransferSide("Nubank", "nu", null, balanceCents = 120000, balanceAfterCents = 70000),
                to = TransferSide("Inter", "in", null, balanceCents = 5000, balanceAfterCents = 55000),
                pendingNote = "Os saldos mudam em 25/12",
                onFromClick = {},
                onToClick = {},
            )
            TransferCard(
                from = TransferSide(
                    name = "Wise",
                    sigla = "wi",
                    balanceCents = 250000,
                    balanceAfterCents = 150000,
                    currencyCode = "USD",
                ),
                to = TransferSide(
                    name = "Revolut",
                    sigla = "re",
                    balanceCents = 90000,
                    balanceAfterCents = 190000,
                    currencyCode = "EUR",
                ),
                onFromClick = {},
                onToClick = {},
            )
            TransferCard(
                from = TransferSide("Nubank", "nu"),
                to = TransferSide(error = "Escolha a conta de destino"),
                onFromClick = {},
                onToClick = {},
            )
        }
    }
}
