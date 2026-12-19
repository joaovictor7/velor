package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text as MaterialText
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ledger_today_down
import app.velor.core.designsystem.resources.ledger_today_go
import app.velor.core.designsystem.resources.ledger_today_up
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

private val pillHeight = VelorTheme.sizing.controlMd
private val pillHorizontalPadding = VelorTheme.spacing.md

/** Floating shortcut back to today: [above] says whether today lies above the visible part of the list. */
@Composable
fun TodayPill(
    modifier: Modifier = Modifier,
    above: Boolean,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.full)
    val description = stringResource(Res.string.ledger_today_go)
    Box(
        modifier = modifier
            .heightIn(min = pillHeight)
            .clip(shape)
            .background(colors.primary, shape)
            .pointerInteraction(shape = shape)
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = pillHorizontalPadding),
        contentAlignment = Alignment.Center,
    ) {
        MaterialText(
            text = stringResource(if (above) Res.string.ledger_today_up else Res.string.ledger_today_down),
            style = VelorTheme.typography.label.copy(fontWeight = FontWeight.SemiBold),
            color = colors.onPrimary,
            maxLines = 1,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        TodayPill(above = true, onClick = { })
    }
}
