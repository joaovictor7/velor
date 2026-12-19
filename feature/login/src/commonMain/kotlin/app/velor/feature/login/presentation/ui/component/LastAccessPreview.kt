package app.velor.feature.login.presentation.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import app.velor.core.designsystem.component.chart.DayBarChart
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalReduceMotion
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.formatBrl
import app.velor.core.domain.model.lastaccess.LastAccessEntry
import app.velor.core.domain.model.lastaccess.LastAccessSnapshot
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_sample_name_1
import app.velor.feature.login.resources.login_sample_name_2
import app.velor.feature.login.resources.login_sample_name_3
import app.velor.feature.login.resources.login_sample_name_4
import app.velor.feature.login.resources.login_sample_name_5
import app.velor.feature.login.resources.login_spending_chart_description
import org.jetbrains.compose.resources.stringResource

private const val DIVIDER_ALPHA = 0.12f
private const val SIGLA_ALPHA = 0.1f
private const val PAST_BAR_ALPHA = 0.6f
private const val FUTURE_BAR_ALPHA = 0.2f
private const val DAY_DIGITS = 2
private const val ROW_ENTRY_DURATION_MILLIS = 600
private const val ROW_ENTRY_DELAY_MILLIS = 150
private const val ROW_ENTRY_STAGGER_MILLIS = 120
private const val CHART_ENTRY_DELAY_MILLIS = 600
private val rowEntryEasing = CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)
private val rowEntryOffset = VelorTheme.spacing.xs
private val valueBlur = VelorTheme.spacing.xs
private val valueBlurInset = VelorTheme.spacing.md
private val dayWidth = VelorTheme.spacing.lg
private val sampleDays = listOf(18, 18, 16, 15, 14)
private val sampleSiglas = listOf("SU", "AS", "PR", "AL", "FA")
private val sampleAmounts = listOf(-16030L, -5590L, -38044L, -2930L, -7200L)
private val sampleSpending = listOf(
    0L, 12000L, 4500L, 0L, 8900L, 23000L, 0L, 15600L, 3200L, 41000L, 0L, 9800L, 27000L, 6100L, 0L, 18800L,
    52000L, 21620L, 9000L, 0L, 14000L, 31000L, 0L, 7700L, 25000L, 0L, 11000L, 19000L, 4800L, 0L, 13000L,
)
private const val SAMPLE_TODAY = 18

@Composable
internal fun LastAccessPreview(
    snapshot: LastAccessSnapshot?,
    wide: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = VelorTheme.colors
    val data = snapshot ?: sampleSnapshot()
    val maxWidth = if (wide) VelorTheme.sizing.maxWidthWide else Dp.Unspecified
    Column(
        modifier = modifier.fillMaxWidth().widthIn(max = maxWidth),
        verticalArrangement = Arrangement.spacedBy(if (wide) VelorTheme.spacing.xxl else VelorTheme.spacing.lg),
    ) {
        if (data.entries.isNotEmpty()) {
            Column {
                data.entries.forEachIndexed { index, entry -> EntryRow(entry = entry, index = index, wide = wide) }
            }
        }
        if (data.dailySpendingCents.isNotEmpty()) {
            val peak = data.dailySpendingCents.max().coerceAtLeast(1L)
            DayBarChart(
                fractions = data.dailySpendingCents.map { it.toFloat() / peak },
                todayIndex = (data.today - 1).coerceIn(0, data.dailySpendingCents.lastIndex),
                height = if (wide) VelorTheme.sizing.chartHeightLg else VelorTheme.sizing.chartHeightMd,
                pastColor = colors.onHero.copy(alpha = PAST_BAR_ALPHA),
                futureColor = colors.onHero.copy(alpha = FUTURE_BAR_ALPHA),
                todayColor = colors.heroIncome,
                labelColor = colors.heroMuted,
                contentDescription = stringResource(Res.string.login_spending_chart_description),
                entryDelayMillis = CHART_ENTRY_DELAY_MILLIS,
            )
        }
    }
}

@Composable
private fun EntryRow(entry: LastAccessEntry, index: Int, wide: Boolean) {
    val colors = VelorTheme.colors
    val reduceMotion = LocalReduceMotion.current
    val progress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val offsetPx = with(LocalDensity.current) { rowEntryOffset.toPx() }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            progress.snapTo(1f)
        } else {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = ROW_ENTRY_DURATION_MILLIS,
                    delayMillis = ROW_ENTRY_DELAY_MILLIS + index * ROW_ENTRY_STAGGER_MILLIS,
                    easing = rowEntryEasing,
                ),
            )
        }
    }
    Column(
        modifier = Modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * offsetPx
        },
    ) {
        Row(
            modifier = Modifier.padding(vertical = if (wide) VelorTheme.spacing.md else VelorTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            Text(
                modifier = Modifier.widthIn(min = dayWidth),
                text = entry.day.toString().padStart(DAY_DIGITS, '0'),
                variant = TextVariant.MonoSmall,
                color = colors.heroMuted,
            )
            Box(
                modifier = Modifier
                    .size(VelorTheme.sizing.controlXs)
                    .background(
                        color = colors.onHero.copy(alpha = SIGLA_ALPHA),
                        shape = RoundedCornerShape(VelorTheme.radius.small),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = entry.sigla, variant = TextVariant.MonoSmall, color = colors.onHero)
            }
            Text(
                modifier = Modifier.weight(1f),
                text = entry.name,
                variant = TextVariant.BodyMedium,
                color = colors.onHero,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                modifier = Modifier
                    .padding(end = valueBlurInset)
                    .blur(valueBlur, BlurredEdgeTreatment.Unbounded),
                text = formatBrl(entry.amountCents, showPlus = true),
                variant = TextVariant.AmountSmall,
                color = if (entry.amountCents > 0) colors.heroIncome else colors.onHero,
            )
        }
        Divider(color = colors.onHero.copy(alpha = DIVIDER_ALPHA))
    }
}

@Composable
private fun sampleSnapshot(): LastAccessSnapshot {
    val names = listOf(
        stringResource(Res.string.login_sample_name_1),
        stringResource(Res.string.login_sample_name_2),
        stringResource(Res.string.login_sample_name_3),
        stringResource(Res.string.login_sample_name_4),
        stringResource(Res.string.login_sample_name_5),
    )
    return remember(names) {
        LastAccessSnapshot(
            entries = names.mapIndexed { index, name ->
                LastAccessEntry(
                    day = sampleDays[index],
                    sigla = sampleSiglas[index],
                    name = name,
                    amountCents = sampleAmounts[index],
                )
            },
            dailySpendingCents = sampleSpending,
            today = SAMPLE_TODAY,
        )
    }
}
