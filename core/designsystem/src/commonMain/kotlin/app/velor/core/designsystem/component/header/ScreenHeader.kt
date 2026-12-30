package app.velor.core.designsystem.component.header

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Constraints
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_back
import app.velor.core.designsystem.resources.ic_bell
import app.velor.core.designsystem.resources.ic_config_filled
import app.velor.core.designsystem.resources.ic_search
import app.velor.core.designsystem.resources.ic_visibility
import app.velor.core.designsystem.resources.toolbar_back_button_content_description
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val headerHeight = VelorTheme.sizing.controlMd
private val titleGap = VelorTheme.spacing.sm
private val actionsGap = VelorTheme.spacing.xs

@Composable
fun ScreenHeader(
    modifier: Modifier = Modifier,
    title: String,
    compact: Boolean = false,
    shrinkTitle: Boolean = false,
    onBack: (() -> Unit)? = null,
    besideTitle: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    if (besideTitle == null) {
        Row(
            modifier = modifier.fillMaxWidth().height(headerHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(titleGap),
        ) {
            Title(
                modifier = Modifier.weight(1f),
                title = title,
                compact = compact,
                shrink = shrinkTitle,
                onBack = onBack,
            )
            if (actions != null) Actions(actions)
        }
    } else {
        Layout(
            modifier = modifier.fillMaxWidth(),
            contents = listOf(
                { Title(title = title, compact = compact, shrink = false, onBack = onBack) },
                { Box { besideTitle() } },
                { Actions(actions) },
            ),
        ) { (titleSlot, besideSlot, actionsSlot), constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val beside = besideSlot.first().measure(loose)
            val trailing = actionsSlot.first().measure(loose)
            val gap = titleGap.roundToPx()
            val trailingWidth = if (trailing.width > 0) trailing.width + gap else 0
            val titleSpace = (constraints.maxWidth - trailingWidth).coerceAtLeast(0)
            val sameLine = titleSlot.first().maxIntrinsicWidth(Constraints.Infinity) + gap + beside.width <= titleSpace
            val titleWidth = if (sameLine) titleSpace - gap - beside.width else titleSpace
            val heading = titleSlot.first().measure(loose.copy(maxWidth = titleWidth))
            val besideHeight = if (sameLine) beside.height else 0
            val line = maxOf(headerHeight.roundToPx(), heading.height, trailing.height, besideHeight)
            layout(constraints.maxWidth, if (sameLine) line else line + beside.height) {
                heading.placeRelative(0, (line - heading.height) / 2)
                if (sameLine) {
                    beside.placeRelative(titleSpace - beside.width, (line - beside.height) / 2)
                } else {
                    beside.placeRelative(0, line)
                }
                trailing.placeRelative(constraints.maxWidth - trailing.width, (line - trailing.height) / 2)
            }
        }
    }
}

@Composable
private fun Title(
    modifier: Modifier = Modifier,
    title: String,
    compact: Boolean,
    shrink: Boolean,
    onBack: (() -> Unit)?,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(titleGap),
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(Res.drawable.ic_back),
                    contentDescription = stringResource(Res.string.toolbar_back_button_content_description),
                )
            }
        }
        Text(
            modifier = Modifier.semantics { heading() },
            text = title,
            variant = if (compact) TextVariant.Title else TextVariant.Display,
            maxLines = 1,
            overflow = if (shrink) TextOverflow.Clip else TextOverflow.Ellipsis,
            shrinkToFit = shrink,
        )
    }
}

@Composable
private fun Actions(content: (@Composable RowScope.() -> Unit)?) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(actionsGap),
    ) {
        content?.invoke(this)
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            ScreenHeader(title = "Análises") {
                IconButton(onClick = { }) {
                    Icon(painter = painterResource(Res.drawable.ic_search), contentDescription = null)
                }
            }
            ScreenHeader(title = "Conta", compact = true, onBack = { })
            ScreenHeader(
                title = "Extrato",
                besideTitle = {
                    MonthSwitcher(label = "Dez", onPrevious = { }, onNext = { }, onLabelClick = { }, compact = true)
                },
            ) {
                IconButton(onClick = { }) {
                    Icon(painter = painterResource(Res.drawable.ic_search), contentDescription = null)
                }
            }
        }
    }
}

@Composable
@Preview(name = "320dp, three actions", widthDp = 320)
private fun ShrinkTitlePreview() {
    VelorTheme {
        ScreenHeader(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            title = "Dezembro",
            shrinkTitle = true,
        ) {
            listOf(Res.drawable.ic_visibility, Res.drawable.ic_bell, Res.drawable.ic_config_filled).forEach { icon ->
                IconButton(onClick = { }) {
                    Icon(painter = painterResource(icon), contentDescription = null)
                }
            }
        }
    }
}
