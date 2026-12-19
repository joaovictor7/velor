package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme

private val headerHorizontalPadding = VelorTheme.spacing.xxs
private val headerTopPadding = VelorTheme.spacing.md
private val headerBottomPadding = VelorTheme.spacing.xs

@Composable
fun DayHeader(
    modifier: Modifier = Modifier,
    label: String,
    totalCents: Long? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = headerHorizontalPadding,
                    end = headerHorizontalPadding,
                    top = headerTopPadding,
                    bottom = headerBottomPadding,
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, variant = TextVariant.Kicker)
            if (totalCents != null) {
                MoneyText(
                    cents = totalCents,
                    type = MoneyType.Muted,
                    variant = TextVariant.MonoCaption,
                    showSign = true,
                )
            }
        }
        Divider()
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column {
            DayHeader(label = "Sex 18", totalCents = -39792)
            DayHeader(label = "Qui 17")
        }
    }
}
