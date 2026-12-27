package app.velor.core.designsystem.component.header

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_chevron_left
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.resources.month_picker_back_to_current
import app.velor.core.designsystem.resources.month_picker_month
import app.velor.core.designsystem.resources.month_picker_month_current
import app.velor.core.designsystem.resources.month_picker_next_year
import app.velor.core.designsystem.resources.month_picker_previous_year
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.fullMonthName
import app.velor.core.designsystem.util.shortMonthName
import kotlinx.datetime.YearMonth
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val MONTHS_PER_YEAR = 12
private const val MONTH_COLUMNS = 3

/**
 * Content of the sheet that picks a month (3 columns by 4 rows, with the year on top); the screen puts it in an
 * `AdaptiveSheet`, whose body scrolls, and gives the title. The year shown starts at the year of [selected] and is
 * kept across rotation. [current] is the actual month: it is marked and,
 * when it is not [selected], a button calls [onSelect] with it. The months after [lastMonth] cannot be picked.
 */
@Composable
fun MonthPicker(
    modifier: Modifier = Modifier,
    selected: YearMonth,
    current: YearMonth,
    lastMonth: YearMonth? = null,
    onSelect: (YearMonth) -> Unit,
) {
    var shownYear by rememberSaveable { mutableIntStateOf(selected.year) }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
        YearRow(
            year = shownYear,
            onPrevious = { shownYear-- },
            onNext = { shownYear++ },
        )
        Column(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            (1..MONTHS_PER_YEAR).chunked(MONTH_COLUMNS).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                ) {
                    row.forEach { month ->
                        val value = YearMonth(shownYear, month)
                        MonthCell(
                            modifier = Modifier.weight(1f),
                            month = month,
                            year = shownYear,
                            isSelected = value == selected,
                            isCurrent = value == current,
                            enabled = lastMonth == null || value <= lastMonth,
                            onClick = { onSelect(value) },
                        )
                    }
                }
            }
        }
        if (selected != current) {
            Button(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(Res.string.month_picker_back_to_current),
                variant = ButtonVariant.Secondary,
                onClick = { onSelect(current) },
            )
        }
    }
}

@Composable
private fun YearRow(
    year: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious) {
            Icon(
                painter = painterResource(Res.drawable.ic_chevron_left),
                contentDescription = stringResource(Res.string.month_picker_previous_year),
            )
        }
        Text(
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            text = year.toString(),
            variant = TextVariant.AmountMedium,
            color = VelorTheme.colors.ink,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        IconButton(onClick = onNext) {
            Icon(
                painter = painterResource(Res.drawable.ic_chevron_right),
                contentDescription = stringResource(Res.string.month_picker_next_year),
            )
        }
    }
}

@Composable
private fun MonthCell(
    modifier: Modifier,
    month: Int,
    year: Int,
    isSelected: Boolean,
    isCurrent: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.medium)
    val highlightCurrent = isCurrent && !isSelected
    val background = if (isSelected) colors.primary else Color.Transparent
    val borderColor = when {
        isSelected -> colors.primary
        highlightCurrent -> colors.accent
        else -> colors.line
    }
    val textColor = when {
        isSelected -> colors.onPrimary
        highlightCurrent -> colors.accent
        else -> colors.ink
    }
    val spoken = stringResource(
        if (isCurrent) Res.string.month_picker_month_current else Res.string.month_picker_month,
        fullMonthName(month),
        year,
    )
    Box(
        modifier = modifier
            .heightIn(min = VelorTheme.sizing.controlMd)
            .alpha(if (enabled) 1f else VelorTheme.opacity.disabled)
            .clip(shape)
            .background(background, shape)
            .border(
                if (highlightCurrent) VelorTheme.stroke.regular else VelorTheme.stroke.hairline,
                borderColor,
                shape,
            )
            .pointerInteraction(shape = shape, enabled = enabled)
            .selectable(selected = isSelected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .clearAndSetSemantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = shortMonthName(month),
            variant = TextVariant.Label,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.lg),
        ) {
            MonthPicker(selected = YearMonth(2026, 12), current = YearMonth(2026, 12), onSelect = {})
            MonthPicker(selected = YearMonth(2026, 9), current = YearMonth(2026, 12), onSelect = {})
            MonthPicker(selected = YearMonth(2025, 9), current = YearMonth(2026, 12), onSelect = {})
            MonthPicker(
                selected = YearMonth(2026, 8),
                current = YearMonth(2026, 9),
                lastMonth = YearMonth(2026, 9),
                onSelect = {},
            )
        }
    }
}

@Composable
@Preview(name = "320dp 1.3x", widthDp = 320)
private fun NarrowLargeFontPreview() {
    VelorTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.3f)) {
            MonthPicker(
                modifier = Modifier.padding(VelorTheme.spacing.md),
                selected = YearMonth(2025, 9),
                current = YearMonth(2026, 12),
                onSelect = {},
            )
        }
    }
}
