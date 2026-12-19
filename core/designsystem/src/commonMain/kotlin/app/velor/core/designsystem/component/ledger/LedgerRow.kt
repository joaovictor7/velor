package app.velor.core.designsystem.component.ledger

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import app.velor.core.designsystem.component.badge.StatusBadge
import app.velor.core.designsystem.component.badge.enums.StatusType
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.category.CategoryBadge
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_check
import app.velor.core.designsystem.resources.ledger_mark_as_paid
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.CategoryIcon
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val rowHorizontalPadding = VelorTheme.spacing.xxs
private val rowVerticalPadding = VelorTheme.spacing.sm
private val rowGap = VelorTheme.spacing.xs
private val textGap = VelorTheme.spacing.xxs
private val payTouchSize = VelorTheme.sizing.controlMd
private val payCircleSize = VelorTheme.sizing.controlXs
private val payBorderWidth = VelorTheme.stroke.regular
private val payIconSize = VelorTheme.sizing.iconSm

@Composable
fun LedgerRow(
    modifier: Modifier = Modifier,
    sigla: String,
    icon: CategoryIcon? = null,
    title: String,
    meta: String? = null,
    amountCents: Long,
    amountType: MoneyType = MoneyType.Neutral,
    status: StatusType? = null,
    note: String? = null,
    noteColor: Color = Color.Unspecified,
    showSign: Boolean = true,
    payDescription: String? = null,
    onPay: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val rowShape = RoundedCornerShape(VelorTheme.radius.small)
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = rowHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(rowGap),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(rowShape)
                    .pointerInteraction(shape = rowShape)
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(vertical = rowVerticalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
            ) {
                if (icon != null) CategoryBadge(icon = icon) else Sigla(text = sigla)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(textGap),
                ) {
                    Text(
                        text = title,
                        variant = TextVariant.BodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (note != null) {
                        Text(text = note, variant = TextVariant.Caption, color = noteColor, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    } else if (meta != null) {
                        Text(
                            text = meta,
                            variant = TextVariant.Caption,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(textGap),
                ) {
                    MoneyText(
                        cents = amountCents,
                        type = amountType,
                        variant = TextVariant.AmountSmall,
                        showSign = showSign,
                    )
                    if (status != null && note == null) StatusBadge(status = status)
                }
            }
            if (onPay != null) PayButton(description = payDescription, onClick = onPay)
        }
        Divider()
    }
}

@Composable
internal fun PayButton(
    modifier: Modifier = Modifier,
    touchSize: Dp = payTouchSize,
    circleSize: Dp = payCircleSize,
    description: String? = null,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    Box(
        modifier = modifier
            .size(touchSize)
            .clip(CircleShape)
            .pointerInteraction(shape = CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(circleSize)
                .border(payBorderWidth, colors.line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                modifier = Modifier.size(payIconSize),
                painter = painterResource(Res.drawable.ic_check),
                contentDescription = description ?: stringResource(Res.string.ledger_mark_as_paid),
                tint = colors.muted,
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column {
            LedgerRow(
                sigla = "in",
                title = "Mercado Zona Sul",
                meta = "Inter · parcela 4/10",
                amountCents = -18742,
                status = StatusType.OnInvoice,
                onClick = { },
            )
            LedgerRow(
                sigla = "nu",
                title = "Conta de luz",
                meta = "vence hoje",
                amountCents = -21050,
                status = StatusType.Pending,
                onPay = { },
                onClick = { },
            )
            LedgerRow(
                sigla = "sa",
                title = "Salário",
                amountCents = 450000,
                amountType = MoneyType.Income,
                onClick = { },
            )
        }
    }
}
