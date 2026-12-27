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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.text.MIN_SHRINK_SCALE
import app.velor.core.designsystem.component.text.NAME_SHRINK_SCALE
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.field_value_description
import app.velor.core.designsystem.resources.ic_calendar
import app.velor.core.designsystem.resources.ic_chevron_down
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val DISABLED_ALPHA = 0.4f

/**
 * Button that shows the current choice and opens a picker. The label is not drawn: the icon or [leading] (for
 * example a [Sigla] with the account logo) says what the field is, and the screen reader announces "label: value".
 * With [error] the border turns to the error colour and the text is drawn under the field unless [showError] is false.
 * [spokenValue] replaces the value for the screen reader (a hidden amount, for instance). The value shrinks a little to
 * fit and then ends in an ellipsis; with [shrinkToFit] it shrinks as much as it needs, for a value that must be whole.
 */
@Composable
fun SelectField(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    spokenValue: String = value,
    icon: DrawableResource? = null,
    leading: (@Composable () -> Unit)? = null,
    error: String? = null,
    showError: Boolean = true,
    shrinkToFit: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    val spoken = stringResource(Res.string.field_value_description, label, spokenValue)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .heightIn(min = VelorTheme.sizing.controlMd)
                .clip(shape)
                .background(colors.surface, shape)
                .border(VelorTheme.stroke.hairline, if (error != null) colors.expense else colors.line, shape)
                .pointerInteraction(shape = shape, enabled = enabled)
                .semantics(mergeDescendants = true) {
                    contentDescription = spoken
                    error?.let { error(it) }
                }
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(
                    start = VelorTheme.spacing.xs,
                    end = VelorTheme.spacing.sm,
                    top = VelorTheme.spacing.xs,
                    bottom = VelorTheme.spacing.xs,
                ),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().clearAndSetSemantics { },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
            ) {
                when {
                    leading != null -> leading()
                    icon != null -> IconBlock(icon = icon)
                }
                Text(
                    modifier = Modifier.weight(1f),
                    text = value,
                    variant = TextVariant.BodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    shrinkToFit = true,
                    minShrinkScale = if (shrinkToFit) MIN_SHRINK_SCALE else NAME_SHRINK_SCALE,
                )
                Icon(
                    modifier = Modifier.size(VelorTheme.sizing.iconSm),
                    painter = painterResource(Res.drawable.ic_chevron_down),
                    contentDescription = null,
                    tint = colors.muted,
                )
            }
        }
        if (error != null && showError) FieldError(text = error)
    }
}

@Composable
private fun IconBlock(icon: DrawableResource) {
    val colors = VelorTheme.colors
    Box(
        modifier = Modifier
            .size(VelorTheme.sizing.controlXs)
            .background(colors.surface2, RoundedCornerShape(VelorTheme.radius.small)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            modifier = Modifier.size(VelorTheme.sizing.iconSm),
            painter = painterResource(icon),
            contentDescription = null,
            tint = colors.ink,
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
            Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                SelectField(
                    modifier = Modifier.weight(1f),
                    label = "Conta",
                    value = "Nubank",
                    leading = { Sigla(text = "nu", size = SiglaSize.Small) },
                    onClick = {},
                )
                SelectField(
                    modifier = Modifier.weight(1f),
                    label = "Data",
                    value = "Hoje",
                    icon = Res.drawable.ic_calendar,
                    onClick = {},
                )
            }
            SelectField(
                label = "Conta",
                value = "Escolha a conta",
                icon = Res.drawable.ic_calendar,
                error = "Escolha uma conta",
                onClick = {},
            )
        }
    }
}
