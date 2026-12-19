package app.velor.core.designsystem.component.chart

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalReduceMotion
import app.velor.core.designsystem.theme.VelorTheme
import kotlin.math.max
import kotlin.math.roundToInt

private val barGap = VelorTheme.spacing.xxs
private val minBarHeight = VelorTheme.spacing.xxs
private const val HALF = 0.5f
private const val ENTRY_START_SCALE = 0.2f
private const val ENTRY_DURATION_MILLIS = 500
private const val ENTRY_STAGGER_MILLIS = 20
private val entryEasing = CubicBezierEasing(0f, 0f, 0.58f, 1f)
private val bottomCenter = TransformOrigin(0.5f, 1f)

@Composable
fun DayBarChart(
    modifier: Modifier = Modifier,
    fractions: List<Float>,
    todayIndex: Int,
    height: Dp,
    pastColor: Color,
    futureColor: Color,
    todayColor: Color,
    labelColor: Color,
    contentDescription: String,
    entryDelayMillis: Int? = null,
) {
    val shape = RoundedCornerShape(VelorTheme.radius.tiny)
    val reduceMotion = LocalReduceMotion.current
    val animateEntry = entryDelayMillis != null && !reduceMotion
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                this.contentDescription = contentDescription
                role = Role.Image
            },
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(barGap),
        ) {
            fractions.forEachIndexed { index, fraction ->
                val color = when {
                    index == todayIndex -> todayColor
                    index < todayIndex -> pastColor
                    else -> futureColor
                }
                val scale = remember { Animatable(if (animateEntry) ENTRY_START_SCALE else 1f) }
                if (entryDelayMillis != null && animateEntry) {
                    LaunchedEffect(Unit) {
                        scale.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = ENTRY_DURATION_MILLIS,
                                delayMillis = entryDelayMillis + index * ENTRY_STAGGER_MILLIS,
                                easing = entryEasing,
                            ),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(minBarHeight + (height - minBarHeight) * fraction.coerceIn(0f, 1f))
                        .graphicsLayer {
                            scaleY = scale.value
                            transformOrigin = bottomCenter
                        }
                        .background(color, shape),
                )
            }
        }
        DayLabels(
            dayCount = fractions.size,
            todayIndex = todayIndex,
            labelColor = labelColor,
            todayColor = todayColor,
        )
    }
}

@Composable
private fun DayLabels(dayCount: Int, todayIndex: Int, labelColor: Color, todayColor: Color) {
    val showToday = todayIndex in 1 until dayCount - 1
    val todayCenter = (todayIndex + HALF) / dayCount
    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            Text(text = "1", variant = TextVariant.MonoSmall, color = labelColor)
            Text(text = dayCount.toString(), variant = TextVariant.MonoSmall, color = labelColor)
            if (showToday) {
                Text(text = (todayIndex + 1).toString(), variant = TextVariant.MonoSmall, color = todayColor)
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(loose) }
        val first = placeables[0]
        val last = placeables[1]
        val today = placeables.getOrNull(2)
        val width = constraints.maxWidth
        layout(width, placeables.maxOf { it.height }) {
            first.placeRelative(0, 0)
            last.placeRelative(width - last.width, 0)
            today?.let {
                val min = first.width
                val maxX = max(min, width - last.width - it.width)
                val x = ((width * todayCenter).roundToInt() - it.width / 2).coerceIn(min, maxX)
                it.placeRelative(x, 0)
            }
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Box(modifier = Modifier.background(VelorTheme.colors.hero).padding(VelorTheme.spacing.md)) {
            DayBarChart(
                fractions = List(31) { ((it * 7) % 10) / 10f },
                todayIndex = 17,
                height = VelorTheme.sizing.chartHeightMd,
                pastColor = VelorTheme.colors.onHero.copy(alpha = 0.6f),
                futureColor = VelorTheme.colors.onHero.copy(alpha = 0.2f),
                todayColor = VelorTheme.colors.heroIncome,
                labelColor = VelorTheme.colors.heroMuted,
                contentDescription = "Spending per day",
            )
        }
    }
}
