package app.velor.core.designsystem.component.hero

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme

private val cardTopPadding = 22.dp
private val cardHorizontalPadding = 20.dp
private val cardBottomPadding = 20.dp
private val cardSpacing = 16.dp

@Composable
fun HeroCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = VelorTheme.colors
    CompositionLocalProvider(LocalContentColor provides colors.onHero) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(colors.hero, RoundedCornerShape(VelorTheme.radius.hero))
                .padding(
                    start = cardHorizontalPadding,
                    end = cardHorizontalPadding,
                    top = cardTopPadding,
                    bottom = cardBottomPadding,
                ),
            verticalArrangement = Arrangement.spacedBy(cardSpacing),
            content = content,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        HeroCard(modifier = Modifier.padding(VelorTheme.spacing.semiLarge)) {
            Text(text = "Hero", variant = TextVariant.Title, color = VelorTheme.colors.onHero)
        }
    }
}
