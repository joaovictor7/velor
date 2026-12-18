package app.velor.core.designsystem.component.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.card.Card
import app.velor.core.designsystem.component.card.CardHeader
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowSizeProvider
import app.velor.core.designsystem.window.WindowWidthClass

private val gridGap = 20.dp
private val primaryWeights = listOf(1.6f, 1f)

class DashboardGridScope internal constructor() {
    internal val items = mutableListOf<@Composable () -> Unit>()

    fun item(content: @Composable () -> Unit) {
        items += content
    }
}

/**
 * Lays [DashboardGridScope.item]s in rows. Expanded windows use one column per entry of [expandedWeights];
 * Medium windows use [mediumColumns] equal columns; Compact windows use a single column.
 */
@Composable
fun DashboardGrid(
    modifier: Modifier = Modifier,
    expandedWeights: List<Float> = primaryWeights,
    mediumColumns: Int = 1,
    gap: Dp = gridGap,
    widthClass: WindowWidthClass = LocalWindowWidthClass.current,
    content: DashboardGridScope.() -> Unit,
) {
    val items = DashboardGridScope().apply(content).items
    val weights = when (widthClass) {
        WindowWidthClass.Expanded -> expandedWeights
        WindowWidthClass.Medium -> List(mediumColumns) { 1f }
        WindowWidthClass.Compact -> listOf(1f)
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
        items.chunked(weights.size).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.Top,
            ) {
                weights.forEachIndexed { index, weight ->
                    val cell = rowItems.getOrNull(index)
                    if (cell != null) {
                        Column(modifier = Modifier.weight(weight)) { cell() }
                    } else {
                        Spacer(modifier = Modifier.weight(weight))
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewCard(title: String) {
    Card {
        CardHeader(title = title)
        Text(text = "Conteúdo")
    }
}

@Composable
@PreviewLightDark
@Preview(name = "Desktop", widthDp = 1280, heightDp = 480)
@Preview(name = "Tablet", widthDp = 1024, heightDp = 480)
@Preview(name = "Phone", widthDp = 390, heightDp = 600)
private fun Preview() {
    VelorTheme {
        WindowSizeProvider {
            DashboardGrid(modifier = Modifier.padding(VelorTheme.spacing.semiLarge)) {
                item { PreviewCard("Resumo") }
                item { PreviewCard("A pagar") }
                item { PreviewCard("Categorias") }
                item { PreviewCard("Contas") }
            }
        }
    }
}
