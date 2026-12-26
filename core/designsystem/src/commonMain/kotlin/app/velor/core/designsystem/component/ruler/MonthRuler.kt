package app.velor.core.designsystem.component.ruler

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.chart.COLUMN_START_SCALE
import app.velor.core.designsystem.component.chart.growUp
import app.velor.core.designsystem.component.chart.rememberEntryScale
import app.velor.core.designsystem.component.hero.HeroCard
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.theme.VelorTheme
import kotlin.math.ceil

private const val PAST_ALPHA = 0.88f
private const val FUTURE_ALPHA = 0.24f
private val rulerHeight = VelorTheme.sizing.controlSm
private val labelGap = VelorTheme.spacing.xs
private val tickGap = VelorTheme.spacing.xxs
private val dotSize = VelorTheme.spacing.xxs
private val minBarHeight = VelorTheme.spacing.xxs
private val barHeightRange = VelorTheme.spacing.lg
private val barRadius = VelorTheme.radius.tiny
private const val ENTRY_DURATION_MILLIS = 400
private const val ENTRY_STAGGER_MILLIS = 10

/** [animateEntry] makes the days grow one after the other when the ruler appears, unless values are hidden. */
@Composable
fun MonthRuler(
    modifier: Modifier = Modifier,
    days: Int,
    today: Int,
    levels: List<Float> = emptyList(),
    markedDays: Set<Int> = emptySet(),
    centerLabel: String? = null,
    pastColor: Color = VelorTheme.colors.onHero.copy(alpha = PAST_ALPHA),
    todayColor: Color = VelorTheme.colors.heroIncome,
    futureColor: Color = VelorTheme.colors.onHero.copy(alpha = FUTURE_ALPHA),
    markColor: Color = VelorTheme.colors.heroExpense,
    labelColor: Color = VelorTheme.colors.heroMuted,
    centerLabelColor: Color = VelorTheme.colors.onHero,
    contentDescription: String? = null,
    animateEntry: Boolean = false,
    onDayClick: ((Int) -> Unit)? = null,
) {
    val hidden = LocalPrivacy.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (contentDescription == null) {
                    Modifier
                } else {
                    Modifier.clearAndSetSemantics {
                        this.contentDescription = contentDescription
                        if (onDayClick != null) {
                            role = Role.Button
                            onClick { onDayClick(today); true }
                        }
                    }
                }
            ),
        verticalArrangement = Arrangement.spacedBy(labelGap),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(rulerHeight)
                .then(
                    if (onDayClick == null) Modifier else Modifier.pointerInput(days, onDayClick) {
                        detectTapGestures { offset ->
                            val day = ceil(offset.x / size.width * days).toInt().coerceIn(1, days)
                            onDayClick(day)
                        }
                    }
                ),
            horizontalArrangement = Arrangement.spacedBy(tickGap),
            verticalAlignment = Alignment.Bottom,
        ) {
            for (day in 1..days) {
                val barColor = when {
                    day < today -> pastColor
                    day == today -> todayColor
                    else -> futureColor
                }
                val level = if (hidden) 0f else levels.getOrNull(day - 1)?.coerceIn(0f, 1f) ?: 0f
                val scale = rememberEntryScale(
                    animate = animateEntry && !hidden,
                    startScale = COLUMN_START_SCALE,
                    durationMillis = ENTRY_DURATION_MILLIS,
                    delayMillis = (day - 1) * ENTRY_STAGGER_MILLIS,
                )
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(tickGap, Alignment.Bottom),
                ) {
                    Box(
                        modifier = Modifier
                            .size(dotSize)
                            .background(if (day in markedDays) markColor else Color.Transparent, CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(minBarHeight + barHeightRange * level)
                            .growUp(scale)
                            .background(barColor, RoundedCornerShape(barRadius))
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = "1", variant = TextVariant.MonoSmall, color = labelColor)
            if (centerLabel != null) {
                Text(text = centerLabel, variant = TextVariant.MonoSmall, color = centerLabelColor)
            }
            Text(text = days.toString(), variant = TextVariant.MonoSmall, color = labelColor)
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        HeroCard(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            MonthRuler(
                days = 31,
                today = 18,
                levels = List(31) { (it % 5) / 4f },
                markedDays = setOf(3, 18, 27),
                centerLabel = "hoje · 18",
                onDayClick = { },
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun HiddenPreview() {
    VelorTheme {
        CompositionLocalProvider(LocalPrivacy provides true) {
            HeroCard(modifier = Modifier.padding(VelorTheme.spacing.md)) {
                MonthRuler(
                    days = 31,
                    today = 18,
                    levels = List(31) { (it % 5) / 4f },
                    markedDays = setOf(3, 18, 27),
                    centerLabel = "hoje · 18",
                )
            }
        }
    }
}
