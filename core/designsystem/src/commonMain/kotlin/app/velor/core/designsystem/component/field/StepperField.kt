package app.velor.core.designsystem.component.field

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.field.enums.StepperSymbols
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.field_value_description
import app.velor.core.designsystem.resources.ic_add
import app.velor.core.designsystem.resources.ic_chevron_left
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.resources.ic_remove
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val DISABLED_ALPHA = 0.4f
private val stepWidth = VelorTheme.sizing.controlSm
private val fieldHeight = VelorTheme.sizing.controlMd
private val stepIconSize = VelorTheme.sizing.iconSm

/**
 * Field whose value changes in place: one button on each side moves it a step, and [onClick], on the value itself,
 * opens the full picker. A null [onPrevious] or [onNext] fades and disables that side (the limit was reached). The
 * [label] is not drawn, only spoken, and a new [value] is announced. With [error] the border turns to the error
 * colour and the text is drawn under the field unless [showError] is false.
 */
@Composable
fun StepperField(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    symbols: StepperSymbols = StepperSymbols.Arrows,
    previousDescription: String,
    nextDescription: String,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    error: String? = null,
    showError: Boolean = true,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    val spoken = stringResource(Res.string.field_value_description, label, value)
    val arrows = symbols == StepperSymbols.Arrows
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .clip(shape)
                .background(colors.surface, shape)
                .border(VelorTheme.stroke.hairline, if (error != null) colors.expense else colors.line, shape),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepButton(
                icon = if (arrows) Res.drawable.ic_chevron_left else Res.drawable.ic_remove,
                description = previousDescription,
                fieldEnabled = enabled,
                onClick = onPrevious,
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = fieldHeight)
                    .pointerInteraction(shape = shape, enabled = enabled)
                    .semantics(mergeDescendants = true) {
                        contentDescription = spoken
                        liveRegion = LiveRegionMode.Polite
                        error?.let { error(it) }
                    }
                    .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    modifier = Modifier.clearAndSetSemantics { },
                    text = value,
                    variant = if (arrows) TextVariant.BodyMedium else TextVariant.AmountSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    shrinkToFit = true,
                )
            }
            StepButton(
                icon = if (arrows) Res.drawable.ic_chevron_right else Res.drawable.ic_add,
                description = nextDescription,
                fieldEnabled = enabled,
                onClick = onNext,
            )
        }
        if (error != null && showError) FieldError(text = error)
    }
}

@Composable
private fun StepButton(
    icon: DrawableResource,
    description: String,
    fieldEnabled: Boolean,
    onClick: (() -> Unit)?,
) {
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    val enabled = fieldEnabled && onClick != null
    Box(
        modifier = Modifier
            .size(width = stepWidth, height = fieldHeight)
            .clip(shape)
            .pointerInteraction(shape = shape, enabled = enabled)
            .clickable(enabled = enabled, role = Role.Button) { onClick?.invoke() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            modifier = Modifier.size(stepIconSize).alpha(if (onClick != null) 1f else DISABLED_ALPHA),
            painter = painterResource(icon),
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
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            listOf("Ontem", "28 dez", "28 dez 2027").forEach { date ->
                StepperField(
                    modifier = Modifier.width(176.dp),
                    label = "Data",
                    value = date,
                    previousDescription = "Dia anterior",
                    nextDescription = "Dia seguinte",
                    onPrevious = { },
                    onNext = { },
                    onClick = { },
                )
            }
            listOf(2, 10).forEach { count ->
                StepperField(
                    modifier = Modifier.width(128.dp),
                    label = "Parcelas",
                    value = "$count×",
                    symbols = StepperSymbols.PlusMinus,
                    previousDescription = "Menos uma parcela",
                    nextDescription = "Mais uma parcela",
                    onPrevious = if (count > 2) { { } } else null,
                    onNext = { },
                    onClick = { },
                )
            }
        }
    }
}
