package app.velor.core.designsystem.component.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.theme.VelorTheme

private val barWidth = VelorTheme.spacing.lg
private val barGap = VelorTheme.spacing.xxs
private val groupGap = VelorTheme.spacing.sm
private val legendWidth = VelorTheme.sizing.iconMd
private val minBarHeight = VelorTheme.spacing.xxs
private const val ENTRY_STAGGER_MILLIS = 50

@Immutable
class Bar(val fraction: Float, val color: Color)

@Immutable
class BarGroup(val label: String, val bars: List<Bar>)

/**
 * Columns grouped by [BarGroup] on a common baseline; each [Bar.fraction] (0 to 1) is a share of [height]. The chart
 * never draws a number: [contentDescription] is what a screen reader says, and the caller decides whether it may carry
 * values. [referenceFraction] (0 to 1, on the same scale as the bars) draws a dashed line across the plot, for an
 * average; [ReferenceLegend] explains it. [wideBars] makes the bars fill the width of their group. While values are
 * hidden every bar sits at the minimum height and the line is not drawn, with the same layout. [animateEntry] makes the
 * bars grow one after the other when the chart appears; to replay it for another period, wrap the chart in `key`.
 */
@Composable
fun BarChart(
    modifier: Modifier = Modifier,
    groups: List<BarGroup>,
    height: Dp,
    contentDescription: String,
    referenceFraction: Float? = null,
    wideBars: Boolean = false,
    animateEntry: Boolean = false,
) {
    val colors = VelorTheme.colors
    val hidden = LocalPrivacy.current
    val shape = RoundedCornerShape(topStart = VelorTheme.radius.small, topEnd = VelorTheme.radius.small)
    val referenceColor = colors.muted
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
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .drawWithContent {
                        drawContent()
                        if (referenceFraction != null && !hidden) {
                            val level = (minBarHeight + (height - minBarHeight) * referenceFraction.coerceIn(0f, 1f))
                            drawReferenceLine(color = referenceColor, y = size.height - level.toPx())
                        }
                    },
                horizontalArrangement = Arrangement.spacedBy(groupGap),
                verticalAlignment = Alignment.Bottom,
            ) {
                groups.forEachIndexed { groupIndex, group ->
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(barGap, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        group.bars.forEachIndexed { barIndex, bar ->
                            val scale = rememberEntryScale(
                                animate = animateEntry && !hidden,
                                startScale = COLUMN_START_SCALE,
                                delayMillis = (groupIndex * group.bars.size + barIndex) * ENTRY_STAGGER_MILLIS,
                            )
                            val barFraction = if (hidden) 0f else bar.fraction.coerceIn(0f, 1f)
                            Box(
                                modifier = Modifier
                                    .then(if (wideBars) Modifier.weight(1f) else Modifier.width(barWidth))
                                    .height(minBarHeight + (height - minBarHeight) * barFraction)
                                    .growUp(scale)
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

/** Explains the dashed line of a [BarChart], for its header. */
@Composable
fun ReferenceLegend(modifier: Modifier = Modifier, text: String) {
    val color = VelorTheme.colors.muted
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        Canvas(modifier = Modifier.size(width = legendWidth, height = VelorTheme.stroke.regular)) {
            drawReferenceLine(color = color, y = size.height / 2)
        }
        Text(text = text, variant = TextVariant.MonoCaption, color = color, maxLines = 1)
    }
}

private fun DrawScope.drawReferenceLine(color: Color, y: Float) {
    val dash = barGap.toPx()
    drawLine(
        color = color,
        start = Offset(0f, y),
        end = Offset(size.width, y),
        strokeWidth = VelorTheme.stroke.regular.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)),
    )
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
                referenceFraction = 0.55f,
            )
            ReferenceLegend(text = "média R$ 2.266,94")
            BarChart(
                groups = listOf("Out" to 0.8f, "Nov" to 1f, "Dez" to 0.9f).map { (label, fraction) ->
                    BarGroup(label, listOf(Bar(fraction, VelorTheme.colors.primary)))
                },
                height = VelorTheme.sizing.barHeight,
                contentDescription = "Category",
                referenceFraction = 0.9f,
                wideBars = true,
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun HiddenPreview() {
    VelorTheme {
        val income = VelorTheme.colors.income
        val expense = VelorTheme.colors.expense
        CompositionLocalProvider(LocalPrivacy provides true) {
            Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
                BarChart(
                    groups = listOf(
                        BarGroup("Out", listOf(Bar(1f, income), Bar(0.6f, expense))),
                        BarGroup("Nov", listOf(Bar(0.7f, income), Bar(0.4f, expense))),
                    ),
                    height = VelorTheme.sizing.barHeight,
                    contentDescription = "Flow, values hidden",
                    referenceFraction = 0.55f,
                )
            }
        }
    }
}
