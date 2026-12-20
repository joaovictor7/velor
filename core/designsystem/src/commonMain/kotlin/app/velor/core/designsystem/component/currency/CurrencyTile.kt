package app.velor.core.designsystem.component.currency

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.currencySymbol

@Composable
internal fun CurrencyTile(
    modifier: Modifier = Modifier,
    code: String,
    minWidth: Dp = VelorTheme.sizing.controlXs,
    minHeight: Dp = VelorTheme.sizing.controlXs,
) {
    Box(
        modifier = modifier
            .clearAndSetSemantics { }
            .defaultMinSize(minWidth = minWidth, minHeight = minHeight)
            .background(VelorTheme.colors.surface2, RoundedCornerShape(VelorTheme.radius.small))
            .padding(horizontal = VelorTheme.spacing.xxs),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = currencySymbol(code), variant = TextVariant.AmountSmall, maxLines = 1)
    }
}
