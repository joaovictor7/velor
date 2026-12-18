package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.ledger.enums.LedgerTableLevel
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ledger_table_account
import app.velor.core.designsystem.resources.ledger_table_amount
import app.velor.core.designsystem.resources.ledger_table_category
import app.velor.core.designsystem.resources.ledger_table_entry
import app.velor.core.designsystem.resources.ledger_table_status
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

private val headerHeight = 42.dp

@Composable
fun LedgerTableHeader(
    modifier: Modifier = Modifier,
    level: LedgerTableLevel,
) {
    val columns = level.columns()
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(headerHeight)
                .padding(horizontal = tableRowHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tableColumnGap),
        ) {
            Spacer(modifier = Modifier.width(tableSiglaColumn))
            HeaderLabel(modifier = Modifier.weight(1f), text = stringResource(Res.string.ledger_table_entry))
            if (level.showCategory) {
                HeaderLabel(
                    modifier = Modifier.width(columns.category),
                    text = stringResource(Res.string.ledger_table_category),
                )
            }
            if (level.showAccount) {
                HeaderLabel(
                    modifier = Modifier.width(columns.account),
                    text = stringResource(Res.string.ledger_table_account),
                )
            }
            if (level.showStatus) {
                HeaderLabel(
                    modifier = Modifier.width(columns.status),
                    text = stringResource(Res.string.ledger_table_status),
                )
            }
            HeaderLabel(
                modifier = Modifier.width(columns.amount),
                text = stringResource(Res.string.ledger_table_amount),
                textAlign = TextAlign.End,
            )
            Spacer(modifier = Modifier.width(tablePayColumn))
        }
        Divider()
    }
}

@Composable
private fun HeaderLabel(
    modifier: Modifier,
    text: String,
    textAlign: TextAlign? = null,
) {
    Text(
        modifier = modifier,
        text = text,
        variant = TextVariant.Kicker,
        textAlign = textAlign,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.semiLarge)) {
            LedgerTableLevel.entries.forEach { LedgerTableHeader(level = it) }
        }
    }
}
