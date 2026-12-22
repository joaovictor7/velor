package app.velor.core.designsystem.component.header

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.sp
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_calendar
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource

/**
 * Filled button that shows the month or period of a screen and opens its picker, with a 48dp touch target. It goes in
 * [ScreenHeader] as `besideTitle`. [description] is what the screen reader says in place of [label].
 */
@Composable
fun CalendarButton(
    modifier: Modifier = Modifier,
    label: String,
    description: String,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(VelorTheme.radius.medium)
    Box(
        modifier = modifier
            .heightIn(min = VelorTheme.sizing.controlMd)
            .clip(shape)
            .pointerInteraction(shape = shape)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = VelorTheme.sizing.controlSm)
                .background(VelorTheme.colors.surface2, shape)
                .padding(horizontal = VelorTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            Icon(
                modifier = Modifier.size(VelorTheme.sizing.iconSm),
                painter = painterResource(Res.drawable.ic_calendar),
                contentDescription = null,
                tint = VelorTheme.colors.ink,
            )
            CalendarLabel(label = label)
        }
    }
}

@Composable
internal fun CalendarLabel(modifier: Modifier = Modifier, label: String) {
    MaterialText(
        modifier = modifier,
        text = label,
        style = VelorTheme.typography.monoCaption.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
        color = VelorTheme.colors.ink,
        maxLines = 1,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Row(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            CalendarButton(label = "Dez", description = "Dezembro de 2026. Escolher mês") { }
            CalendarButton(label = "Este mês", description = "Este mês. Escolher período") { }
        }
    }
}
