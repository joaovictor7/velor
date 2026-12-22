package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.badge.enums.StatusType
import app.velor.core.designsystem.component.ledger.enums.LedgerTableLevel
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.theme.VelorTheme
import kotlinx.datetime.LocalDate

private val tableRadius = VelorTheme.radius.card

/**
 * Bordered lazy table that picks a [LedgerTableLevel] from its own width and passes it to [content]. It needs a
 * bounded height. Use `stickyHeader { LedgerTableDayHeader(...) }` for the day groups.
 */
@Composable
fun LedgerTable(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.(level: LedgerTableLevel) -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(tableRadius)
    BoxWithConstraints(
        modifier = modifier
            .clip(shape)
            .background(colors.surface, shape)
            .border(VelorTheme.stroke.hairline, colors.line, shape),
    ) {
        val level = LedgerTableLevel.fromWidth(maxWidth)
        LazyColumn(state = state) {
            item(key = HEADER_KEY, contentType = HEADER_KEY) { LedgerTableHeader(level = level) }
            content(level)
        }
    }
}

private const val HEADER_KEY = "ledger-table-header"

@Composable
private fun PreviewTable(modifier: Modifier = Modifier) {
    val today = LocalDate(2026, 12, 18)
    LedgerTable(modifier = modifier) { level ->
        stickyHeader(key = "today", contentType = "today") {
            LedgerTableDayHeader(date = today, today = today, balanceCents = 163425)
        }
        item(key = "r1", contentType = "row") {
            LedgerTableRow(
                level = level,
                sigla = "in",
                title = "Mercado Zona Sul",
                meta = "parcela 4/10",
                category = "Mercado",
                account = "Inter",
                status = StatusType.Pending,
                amountCents = -18742,
                onPay = { },
                onClick = { },
            )
        }
        item(key = "r2", contentType = "row") {
            LedgerTableRow(
                level = level,
                sigla = "sa",
                title = "Salário",
                category = "Renda",
                account = "Nubank",
                status = StatusType.Receivable,
                amountCents = 450000,
                amountType = MoneyType.Income,
                selected = true,
                onClick = { },
            )
        }
        stickyHeader(key = "day-17", contentType = "day") {
            LedgerTableDayHeader(date = LocalDate(2026, 12, 17), today = today, totalCents = -2150)
        }
        item(key = "r3", contentType = "row") {
            LedgerTableRow(
                level = level,
                sigla = "nu",
                title = "Assinatura",
                category = "Serviços",
                account = "Nubank",
                status = StatusType.Paid,
                amountCents = -2150,
                onClick = { },
            )
        }
    }
}

@Composable
@PreviewLightDark
@Preview(name = "Wide", widthDp = 1000, heightDp = 360)
@Preview(name = "Medium", widthDp = 700, heightDp = 360)
@Preview(name = "Narrow", widthDp = 390, heightDp = 360)
private fun Preview() {
    VelorTheme {
        PreviewTable(modifier = Modifier.height(340.dp))
    }
}
