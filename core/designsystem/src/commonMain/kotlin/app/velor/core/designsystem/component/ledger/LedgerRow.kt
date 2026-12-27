package app.velor.core.designsystem.component.ledger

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import app.velor.core.designsystem.component.badge.StatusBadge
import app.velor.core.designsystem.component.badge.UnsentBadge
import app.velor.core.designsystem.component.badge.unsentState
import app.velor.core.designsystem.component.badge.enums.DueUrgency
import app.velor.core.designsystem.component.badge.enums.StatusType
import app.velor.core.designsystem.component.badge.foreground
import app.velor.core.designsystem.component.category.CategoryBadge
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.flow.FlowIcon
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_check
import app.velor.core.designsystem.resources.ledger_mark_as_paid
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.domain.finance.model.CategoryIcon
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val rowHorizontalPadding = VelorTheme.spacing.xxs
private val rowVerticalPadding = VelorTheme.spacing.sm
private val rowGap = VelorTheme.spacing.xs
private val textGap = VelorTheme.spacing.xxs
private val payTouchSize = VelorTheme.sizing.controlMd
private val payCircleSize = VelorTheme.sizing.iconMd
private val payBorderWidth = VelorTheme.stroke.regular
private val payLaterBorderWidth = VelorTheme.stroke.hairline
private val payIconSize = VelorTheme.sizing.iconSm
private val flowIconSize = VelorTheme.sizing.iconXl

/**
 * Row of a transaction list. The leading mark is, in order of precedence, [leading], the [flow] icon (transfers), the
 * category [icon] or the [sigla]. [supporting] replaces [meta]; a [note] replaces both and the status badge. A
 * [resolved] row shows a filled check in the place of the pay button, which is a button too when [onMarkPending] is
 * given ([payStateDescription] is then its spoken state); with neither, the amount goes up to the edge. An [unsent]
 * row has the unsent seal on its leading mark and says it is not in the account yet. [onClickLabel] is what the
 * row's action is called for a screen reader; [divider] false drops the line under the row. [selected] marks the row
 * whose detail is open beside the list.
 */
@Composable
fun LedgerRow(
    modifier: Modifier = Modifier,
    sigla: String,
    icon: CategoryIcon? = null,
    title: String,
    meta: String? = null,
    amountCents: Long,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    amountType: MoneyType = MoneyType.Neutral,
    status: StatusType? = null,
    note: String? = null,
    noteColor: Color = Color.Unspecified,
    showSign: Boolean = true,
    payDescription: String? = null,
    payStateDescription: String? = null,
    onPay: (() -> Unit)? = null,
    onMarkPending: (() -> Unit)? = null,
    flow: FlowType? = null,
    leading: (@Composable () -> Unit)? = null,
    supporting: (@Composable () -> Unit)? = null,
    urgency: DueUrgency = DueUrgency.Later,
    resolved: Boolean = false,
    statementMonth: Int? = null,
    unsent: Boolean = false,
    onClickLabel: String? = null,
    divider: Boolean = true,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val rowShape = RoundedCornerShape(VelorTheme.radius.small)
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (selected) VelorTheme.colors.surface2 else Color.Transparent, rowShape)
                .padding(end = rowHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(rowGap),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(rowShape)
                    .pointerInteraction(shape = rowShape)
                    .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
                    .selectedState(selected)
                    .unsentState(unsent)
                    .padding(start = rowHorizontalPadding, top = rowVerticalPadding, bottom = rowVerticalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
            ) {
                UnsentBadge(unsent = unsent) {
                    when {
                        leading != null -> leading()
                        flow != null -> Box(
                            modifier = Modifier.size(SiglaSize.Regular.size),
                            contentAlignment = Alignment.Center,
                        ) {
                            FlowIcon(flow = flow, size = flowIconSize)
                        }
                        icon != null -> CategoryBadge(icon = icon)
                        else -> Sigla(text = sigla)
                    }
                }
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
                    } else if (supporting != null) {
                        supporting()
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
                        currencyCode = currencyCode,
                        type = amountType,
                        variant = TextVariant.AmountSmall,
                        showSign = showSign,
                    )
                    if (status != null && note == null) StatusBadge(status = status, statementMonth = statementMonth)
                }
            }
            when {
                onPay != null -> PayButton(description = payDescription, urgency = urgency, onClick = onPay)
                resolved -> PayButton(
                    description = payDescription,
                    paidState = payStateDescription,
                    resolved = true,
                    onClick = onMarkPending,
                )
            }
        }
        if (divider) Divider()
    }
}

@Composable
internal fun PayButton(
    modifier: Modifier = Modifier,
    touchSize: Dp = payTouchSize,
    circleSize: Dp = payCircleSize,
    description: String? = null,
    paidState: String? = null,
    urgency: DueUrgency = DueUrgency.Later,
    resolved: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = VelorTheme.colors
    val spoken = description ?: stringResource(Res.string.ledger_mark_as_paid)
    if (resolved || onClick == null) {
        val markPending = onClick.takeIf { resolved }
        val checkModifier = if (markPending != null) {
            Modifier
                .clip(CircleShape)
                .pointerInteraction(shape = CircleShape)
                .semantics {
                    contentDescription = spoken
                    if (paidState != null) stateDescription = paidState
                }
                .clickable(role = Role.Button, onClick = markPending)
        } else {
            Modifier.semantics { if (description != null) contentDescription = description }
        }
        Box(
            modifier = modifier.size(touchSize).then(checkModifier),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier.size(circleSize).background(colors.flowIncome, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    modifier = Modifier.size(payIconSize),
                    painter = painterResource(Res.drawable.ic_check),
                    contentDescription = null,
                    tint = colors.onFlow,
                )
            }
        }
        return
    }
    Box(
        modifier = modifier
            .size(touchSize)
            .clip(CircleShape)
            .pointerInteraction(shape = CircleShape)
            .semantics { contentDescription = spoken }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(circleSize)
                .border(
                    width = if (urgency == DueUrgency.Later) payLaterBorderWidth else payBorderWidth,
                    color = urgency.foreground(),
                    shape = CircleShape,
                ),
        )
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
                status = StatusType.DueToday,
                urgency = DueUrgency.Today,
                onPay = { },
                onClick = { },
            )
            LedgerRow(
                sigla = "sa",
                title = "Salário",
                amountCents = 450000,
                amountType = MoneyType.Income,
                resolved = true,
                onClick = { },
            )
            LedgerRow(
                sigla = "tr",
                title = "Transferência",
                amountCents = -100000,
                flow = FlowType.Transfer,
                supporting = {
                    LedgerSupportLine(
                        account = LedgerAccountMark("Inter", null),
                        transferTo = LedgerAccountMark("Nubank", null),
                    )
                },
                onClick = { },
            )
        }
    }
}
