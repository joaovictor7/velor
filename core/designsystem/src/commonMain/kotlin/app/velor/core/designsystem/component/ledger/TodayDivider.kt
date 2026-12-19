package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.em
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme

private val markerRadius = VelorTheme.radius.small
private val markerHorizontalPadding = VelorTheme.spacing.xs
private val markerVerticalPadding = VelorTheme.spacing.xxs
private val dividerPadding = PaddingValues(top = VelorTheme.spacing.md, bottom = VelorTheme.spacing.xs)
private val lineThickness = VelorTheme.stroke.regular

@Composable
fun TodayDivider(
    modifier: Modifier = Modifier,
    label: String,
    contentPadding: PaddingValues = dividerPadding,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = VelorTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            MaterialText(
                modifier = Modifier
                    .background(colors.primary, RoundedCornerShape(markerRadius))
                    .padding(horizontal = markerHorizontalPadding, vertical = markerVerticalPadding),
                text = label.uppercase(),
                style = VelorTheme.typography.monoSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.em),
                color = colors.onPrimary,
                maxLines = 1,
            )
            Box(modifier = Modifier.weight(1f))
            trailing?.invoke()
        }
        Spacer(modifier = Modifier.fillMaxWidth().height(lineThickness).background(colors.primary))
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        TodayDivider(label = "Hoje · sex 18") {
            MoneyText(cents = 163425, type = MoneyType.Muted, variant = TextVariant.MonoCaption)
        }
    }
}
