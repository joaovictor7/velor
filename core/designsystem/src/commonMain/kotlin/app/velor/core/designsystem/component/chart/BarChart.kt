package app.velor.core.designsystem.component.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme

private val barWidth = VelorTheme.spacing.lg
private val barGap = VelorTheme.spacing.xxs
private val groupGap = VelorTheme.spacing.sm
private val minBarHeight = VelorTheme.spacing.xxs

@Immutable
class Bar(val fraction: Float, val color: Color)

@Immutable
class BarGroup(val label: String, val bars: List<Bar>)

/**
 * Columns grouped by [BarGroup] on a common baseline; each [Bar.fraction] (0 to 1) is a share of [height]. The chart
 * never draws a number: [contentDescription] is what a screen reader says, and the caller decides whether it may carry
 * values.
 */
@Composable
fun BarChart(
    modifier: Modifier = Modifier,
    groups: List<BarGroup>,
    height: Dp,
    contentDescription: String,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(topStart = VelorTheme.radius.small, topEnd = VelorTheme.radius.small)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                this.contentDescription = contentDescription
                role = Role.Image
            },
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().height(height),
                horizontalArrangement = Arrangement.spacedBy(groupGap),
                verticalAlignment = Alignment.Bottom,
            ) {
                groups.forEach { group ->
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(barGap, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        group.bars.forEach { bar ->
                            Box(
                                modifier = Modifier
                                    .width(barWidth)
                                    .height(minBarHeight + (height - minBarHeight) * bar.fraction.coerceIn(0f, 1f))
                                    .background(bar.color, shape),
                            )
                        }
                    }
                }
            }
            Divider()
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(groupGap)) {
            groups.forEach { group ->
                Text(
                    modifier = Modifier.weight(1f),
                    text = group.label,
                    variant = TextVariant.MonoSmall,
                    color = colors.muted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            BarChart(
                groups = listOf(
                    BarGroup("Out", listOf(Bar(1f, VelorTheme.colors.income), Bar(0.6f, VelorTheme.colors.expense))),
                    BarGroup("Nov", listOf(Bar(0.7f, VelorTheme.colors.income), Bar(0.4f, VelorTheme.colors.expense))),
                    BarGroup("Dez", listOf(Bar(0.9f, VelorTheme.colors.income), Bar(0.3f, VelorTheme.colors.expense))),
                ),
                height = VelorTheme.sizing.barHeight,
                contentDescription = "Flow",
            )
        }
    }
}
