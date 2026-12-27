package app.velor.core.designsystem.component.header

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.resources.month_next
import app.velor.core.designsystem.resources.month_previous
import app.velor.core.designsystem.resources.month_switcher_label_action
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val buttonSize = VelorTheme.sizing.controlSm
private val compactButtonSize = DpSize(VelorTheme.sizing.controlXs, VelorTheme.sizing.controlMd)
private val buttonRadius = VelorTheme.radius.medium
private val chevronSize = VelorTheme.sizing.iconSm
private val labelHorizontalPadding = VelorTheme.spacing.xs
private val switcherGap = VelorTheme.spacing.xxs

/**
 * Month label between the previous and next buttons. With [onLabelClick] the label becomes a [CalendarButton], read as
 * [labelDescription] (or [label]) followed by "choose month"; without it the label is plain text. [compact] is for
 * sharing a line with a title: narrower arrows, just as tall to touch. [nextEnabled] is false at the last month.
 */
@Composable
fun MonthSwitcher(
    modifier: Modifier = Modifier,
    label: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onLabelClick: (() -> Unit)? = null,
    labelDescription: String? = null,
    compact: Boolean = false,
    nextEnabled: Boolean = true,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 0.dp else switcherGap),
    ) {
        SwitcherButton(
            description = stringResource(Res.string.month_previous),
            rotation = 180f,
            compact = compact,
            onClick = onPrevious,
        )
        if (onLabelClick == null) {
            CalendarLabel(modifier = Modifier.padding(horizontal = labelHorizontalPadding), label = label)
        } else {
            CalendarButton(
                label = label,
                description = stringResource(Res.string.month_switcher_label_action, labelDescription ?: label),
                onClick = onLabelClick,
            )
        }
        SwitcherButton(
            description = stringResource(Res.string.month_next),
            rotation = 0f,
            compact = compact,
            enabled = nextEnabled,
            onClick = onNext,
        )
    }
}

@Composable
private fun SwitcherButton(
    description: String,
    rotation: Float,
    compact: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(buttonRadius)
    Box(
        modifier = Modifier
            .size(if (compact) compactButtonSize else DpSize(buttonSize, buttonSize))
            .alpha(if (enabled) 1f else VelorTheme.opacity.disabled)
            .clip(shape)
            .pointerInteraction(shape = shape, enabled = enabled)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            modifier = Modifier.size(chevronSize).rotate(rotation),
            painter = painterResource(Res.drawable.ic_chevron_right),
            contentDescription = description,
            tint = VelorTheme.colors.muted,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
        ) {
            MonthSwitcher(label = "DEZ 2026", onPrevious = { }, onNext = { })
            MonthSwitcher(
                label = "Dezembro",
                labelDescription = "Dezembro de 2026",
                onPrevious = { },
                onNext = { },
                onLabelClick = { },
            )
            MonthSwitcher(label = "Dez", onPrevious = { }, onNext = { }, onLabelClick = { }, compact = true)
            MonthSwitcher(label = "DEZ 2026", onPrevious = { }, onNext = { }, onLabelClick = { }, nextEnabled = false)
        }
    }
}
