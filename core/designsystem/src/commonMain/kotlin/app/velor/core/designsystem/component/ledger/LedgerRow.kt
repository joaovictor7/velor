package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import app.velor.core.designsystem.component.badge.unsentState
import app.velor.core.designsystem.component.badge.enums.DueUrgency
import app.velor.core.designsystem.component.badge.enums.StatusType
import app.velor.core.designsystem.component.badge.foreground
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.money.enums.MoneyType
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
private val payTouchSize = VelorTheme.sizing.controlMd
private val payReservedWidth = rowGap + payTouchSize + rowHorizontalPadding
private val payCircleSize = VelorTheme.sizing.iconMd
private val payBorderWidth = VelorTheme.stroke.regular
private val payLaterBorderWidth = VelorTheme.stroke.hairline
private val payIconSize = VelorTheme.sizing.iconSm

@Composable
fun LedgerRow(
    modifier: Modifier = Modifier,
    sigla: String,
    icon: CategoryIcon? = null,
    title: String,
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
    val showsPayButton = onPay != null || resolved
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (selected) VelorTheme.colors.surface2 else Color.Transparent, rowShape),
            contentAlignment = Alignment.CenterEnd,
        ) {
            LedgerRowContent(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .pointerInteraction(shape = rowShape)
                    .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
                    .selectedState(selected)
                    .unsentState(unsent)
                    .padding(
                        start = rowHorizontalPadding,
                        top = rowVerticalPadding,
                        end = if (showsPayButton) payReservedWidth else rowHorizontalPadding,
                        bottom = rowVerticalPadding,
                    ),
                sigla = sigla,
                icon = icon,
                title = title,
                amountCents = amountCents,
                currencyCode = currencyCode,
                amountType = amountType,
                status = status,
                note = note,
                noteColor = noteColor,
                showSign = showSign,
                flow = flow,
                leading = leading,
                supporting = supporting,
                statementMonth = statementMonth,
                unsent = unsent,
            )
            if (showsPayButton) {
                PayButton(
                    modifier = Modifier.padding(end = rowHorizontalPadding),
                    description = payDescription,
                    paidState = payStateDescription,
                    urgency = urgency,
                    resolved = resolved && onPay == null,
                    onClick = onPay ?: onMarkPending,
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
                modifier = Modifier.size(payCircleSize).background(colors.flowIncome, CircleShape),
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
                .size(payCircleSize)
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
                amountCents = -18742,
                status = StatusType.OnInvoice,
                onClick = { },
            )
            LedgerRow(
                sigla = "nu",
                title = "Conta de luz",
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
