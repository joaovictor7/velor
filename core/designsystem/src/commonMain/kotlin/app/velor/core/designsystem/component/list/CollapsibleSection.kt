package app.velor.core.designsystem.component.list

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.account.AccountCompactRow
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalReduceMotion
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_archive
import app.velor.core.designsystem.resources.ic_chevron_down
import app.velor.core.designsystem.resources.section_collapsed
import app.velor.core.designsystem.resources.section_expanded
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val TOGGLE_MILLIS = 200
private const val EXPANDED_ROTATION = 180f
private val headerMinHeight = VelorTheme.sizing.controlMd
private val headerIconSize = VelorTheme.sizing.iconMd

/**
 * A quiet header that shows or hides [content], for items that matter less than the rest of the screen. The caller
 * holds [expanded], so it decides the initial state and how long it lasts. [content] leaves the composition while
 * collapsed. [trailing] sits before the arrow and is read with the header, such as the total of the hidden items.
 */
@Composable
fun CollapsibleSection(
    modifier: Modifier = Modifier,
    title: String,
    count: Int? = null,
    icon: DrawableResource? = null,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    Column(modifier = modifier.fillMaxWidth()) {
        CollapsibleHeader(
            title = title,
            count = count,
            icon = icon,
            expanded = expanded,
            reduceMotion = reduceMotion,
            trailing = trailing,
            onClick = { onExpandedChange(!expanded) },
        )
        AnimatedVisibility(
            visible = expanded,
            enter = if (reduceMotion) {
                EnterTransition.None
            } else {
                expandVertically(tween(TOGGLE_MILLIS)) + fadeIn(tween(TOGGLE_MILLIS))
            },
            exit = if (reduceMotion) {
                ExitTransition.None
            } else {
                shrinkVertically(tween(TOGGLE_MILLIS)) + fadeOut(tween(TOGGLE_MILLIS))
            },
        ) {
            content()
        }
    }
}

@Composable
private fun CollapsibleHeader(
    title: String,
    count: Int?,
    icon: DrawableResource?,
    expanded: Boolean,
    reduceMotion: Boolean,
    trailing: (@Composable () -> Unit)?,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.small)
    val state = stringResource(if (expanded) Res.string.section_expanded else Res.string.section_collapsed)
    val rotation by animateFloatAsState(
        targetValue = if (expanded) EXPANDED_ROTATION else 0f,
        animationSpec = if (reduceMotion) snap() else tween(TOGGLE_MILLIS),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .pointerInteraction(shape = shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { stateDescription = state }
            .defaultMinSize(minHeight = headerMinHeight)
            .padding(horizontal = VelorTheme.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        if (icon != null) {
            Icon(
                modifier = Modifier.size(headerIconSize),
                painter = painterResource(icon),
                contentDescription = null,
                tint = colors.muted,
            )
        }
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            Text(
                modifier = Modifier.weight(1f, fill = false),
                text = title,
                variant = TextVariant.BodySmall,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (count != null) {
                Text(text = count.toString(), variant = TextVariant.MonoCaption, color = colors.muted)
            }
        }
        trailing?.invoke()
        Icon(
            modifier = Modifier.size(headerIconSize).rotate(rotation),
            painter = painterResource(Res.drawable.ic_chevron_down),
            contentDescription = null,
            tint = colors.muted,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            listOf(false, true).forEach { expanded ->
                CollapsibleSection(
                    title = "Arquivadas",
                    count = 2,
                    icon = Res.drawable.ic_archive,
                    expanded = expanded,
                    onExpandedChange = {},
                    trailing = {
                        MoneyText(cents = 1240, type = MoneyType.Muted, variant = TextVariant.AmountSmall)
                    },
                ) {
                    Column {
                        AccountCompactRow(sigla = "nu", name = "Nubank", balanceCents = 0) {}
                        AccountCompactRow(sigla = "c6", name = "C6 Bank", balanceCents = 1240) {}
                    }
                }
            }
        }
    }
}
