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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import app.velor.core.designsystem.component.chart.DayBarChart
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.composition.LocalReduceMotion
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.formatBrl
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.model.lastaccess.LastAccessEntry
import app.velor.core.domain.model.lastaccess.LastAccessSnapshot
import app.velor.feature.login.presentation.ui.lastaccess.LastAccessState
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_last_access_entry_expense
import app.velor.feature.login.resources.login_last_access_entry_income
import app.velor.feature.login.resources.login_last_access_entry_transfer
import app.velor.feature.login.resources.login_last_access_value_hidden
import app.velor.feature.login.resources.login_sample_name_1
import app.velor.feature.login.resources.login_sample_name_2
import app.velor.feature.login.resources.login_sample_name_3
import app.velor.feature.login.resources.login_sample_name_4
import app.velor.feature.login.resources.login_sample_name_5
import app.velor.feature.login.resources.login_spending_chart_description
import kotlinx.datetime.YearMonth
import org.jetbrains.compose.resources.stringResource

private const val DIVIDER_ALPHA = 0.12f
private const val SIGLA_ALPHA = 0.1f
private const val PAST_BAR_ALPHA = 0.6f
private const val FUTURE_BAR_ALPHA = 0.2f
private const val DAY_DIGITS = 2
private const val COMPACT_ENTRY_COUNT = 3
private const val FULL_SHARE = 100f
private const val MASKED_VALUE = "••••"
private const val PLACEHOLDER_CENTS = 12_345L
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
private val sampleSiglas = listOf("NU", "IT", "NU", "BB", "IT")
private val sampleShares = listOf(
    0, 23, 9, 0, 17, 44, 0, 30, 6, 79, 0, 19, 52, 12, 0, 36, 100, 42, 17, 0, 27, 60, 0, 15, 48, 0, 21, 37, 9, 0, 25,
)

private const val SAMPLE_TODAY = 18
private const val SAMPLE_YEAR = 2026

private fun placeholderValue(type: TransactionType) = when (type) {
    TransactionType.INCOME -> formatBrl(PLACEHOLDER_CENTS, showPlus = true)
    TransactionType.TRANSFER -> formatBrl(PLACEHOLDER_CENTS)
    else -> formatBrl(-PLACEHOLDER_CENTS, showPlus = true)
}

@Composable
internal fun LastAccessPreview(
    lastAccess: LastAccessState,
    wide: Boolean,
    modifier: Modifier = Modifier,
) {
    if (lastAccess is LastAccessState.Loading) return
    val colors = VelorTheme.colors
    val data = (lastAccess as? LastAccessState.Recorded)?.snapshot ?: sampleSnapshot()
    val entries = if (wide) data.entries else data.entries.take(COMPACT_ENTRY_COUNT)
    val hideValues = LocalPrivacy.current
    val maxWidth = if (wide) VelorTheme.sizing.maxWidthWide else Dp.Unspecified
    Column(
        modifier = modifier.fillMaxWidth().widthIn(max = maxWidth),
        verticalArrangement = Arrangement.spacedBy(if (wide) VelorTheme.spacing.xxl else VelorTheme.spacing.lg),
    ) {
        if (entries.isNotEmpty()) {
            Column {
                entries.forEachIndexed { index, entry ->
                    EntryRow(entry = entry, index = index, wide = wide, hideValues = hideValues)
                }
            }
        }
        if (data.spendingShares.isNotEmpty()) {
            DayBarChart(
                fractions = data.spendingShares.map { it / FULL_SHARE },
                todayIndex = data.today?.let { (it - 1).coerceIn(0, data.spendingShares.lastIndex) }
                    ?: data.spendingShares.size,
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
private fun EntryRow(entry: LastAccessEntry, index: Int, wide: Boolean, hideValues: Boolean) {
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
    val entryKind = stringResource(
        when (entry.type) {
            TransactionType.INCOME -> Res.string.login_last_access_entry_income
            TransactionType.TRANSFER -> Res.string.login_last_access_entry_transfer
            else -> Res.string.login_last_access_entry_expense
        },
    )
    Column(
        modifier = Modifier
            .graphicsLayer {
                alpha = progress.value
                translationY = (1f - progress.value) * offsetPx
            }
            .semantics(mergeDescendants = true) {},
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
                Text(
                    modifier = Modifier.clearAndSetSemantics {},
                    text = entry.sigla,
                    variant = TextVariant.MonoSmall,
                    color = colors.onHero,
                )
            }
            Text(
                modifier = Modifier.weight(1f),
                text = entry.name,
                variant = TextVariant.BodyMedium,
                color = colors.onHero,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val hiddenDescription = "$entryKind, ${stringResource(Res.string.login_last_access_value_hidden)}"
            Text(
                modifier = Modifier
                    .padding(end = valueBlurInset)
                    .then(if (hideValues) Modifier else Modifier.blur(valueBlur, BlurredEdgeTreatment.Unbounded))
                    .clearAndSetSemantics { contentDescription = hiddenDescription },
                text = if (hideValues) MASKED_VALUE else placeholderValue(entry.type),
                variant = TextVariant.AmountSmall,
                color = if (entry.type == TransactionType.INCOME) colors.heroIncome else colors.onHero,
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
            userId = "",
            month = YearMonth(SAMPLE_YEAR, 1),
            entries = names.mapIndexed { index, name ->
                LastAccessEntry(
                    day = sampleDays[index],
                    sigla = sampleSiglas[index],
                    name = name,
                    type = TransactionType.EXPENSE,
                )
            },
            spendingShares = sampleShares,
            today = SAMPLE_TODAY,
        )
    }
}
