package app.velor.core.designsystem.component.currency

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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.currency_locked_description
import app.velor.core.designsystem.resources.currency_locked_reason
import app.velor.core.designsystem.resources.field_value_description
import app.velor.core.designsystem.resources.ic_chevron_down
import app.velor.core.designsystem.resources.ic_lock
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The currency of an account: the symbol tile and the code. With [onClick] it opens the currency picker. When [locked]
 * it ignores the click, turns to the surface colour of disabled fields, shows a padlock instead of the arrow, and a
 * screen reader hears the name of the currency and that it is locked; show [CurrencyLockedNote] under the row.
 * [label] is only spoken, as in `SelectField`.
 */
@Composable
fun CurrencyField(
    modifier: Modifier = Modifier,
    label: String,
    currencyCode: String,
    locked: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    val value = stringResource(Res.string.field_value_description, label, currencyName(currencyCode))
    val spoken = if (locked) stringResource(Res.string.currency_locked_description, value) else value
    val interactive = !locked && onClick != null
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = VelorTheme.sizing.controlMd)
            .clip(shape)
            .background(if (locked) colors.surface2 else colors.surface, shape)
            .border(VelorTheme.stroke.hairline, colors.line, shape)
            .pointerInteraction(shape = shape, enabled = interactive)
            .semantics(mergeDescendants = true) { contentDescription = spoken }
            .then(
                if (!locked && onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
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
            CurrencyTile(code = currencyCode)
            Text(
                modifier = Modifier.weight(1f),
                text = currencyCode.uppercase(),
                variant = TextVariant.AmountSmall,
                maxLines = 1,
            )
            Icon(
                modifier = Modifier.size(VelorTheme.sizing.iconSm),
                painter = painterResource(if (locked) Res.drawable.ic_lock else Res.drawable.ic_chevron_down),
                contentDescription = null,
                tint = colors.muted,
            )
        }
    }
}

/** Why the currency of an account cannot be changed; goes under the row of the currency and the opening balance. */
@Composable
fun CurrencyLockedNote(modifier: Modifier = Modifier) {
    Text(
        modifier = modifier.fillMaxWidth(),
        text = stringResource(Res.string.currency_locked_reason),
        variant = TextVariant.BodySmall,
        color = VelorTheme.colors.muted,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
                CurrencyField(modifier = Modifier.weight(1f), label = "Moeda", currencyCode = "USD", onClick = {})
                CurrencyField(modifier = Modifier.weight(1f), label = "Moeda", currencyCode = "BRL", locked = true)
            }
            CurrencyLockedNote()
        }
    }
}
