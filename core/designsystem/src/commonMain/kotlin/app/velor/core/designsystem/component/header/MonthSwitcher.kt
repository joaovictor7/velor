package app.velor.core.designsystem.component.header

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.sp
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.resources.month_next
import app.velor.core.designsystem.resources.month_previous
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val buttonSize = VelorTheme.sizing.controlSm
private val buttonRadius = VelorTheme.radius.medium
private val chevronSize = VelorTheme.sizing.iconSm
private val labelHorizontalPadding = VelorTheme.spacing.xs
private val switcherGap = VelorTheme.spacing.xxs

@Composable
fun MonthSwitcher(
    modifier: Modifier = Modifier,
    label: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(switcherGap),
    ) {
        SwitcherButton(
            description = stringResource(Res.string.month_previous),
            rotation = 180f,
            onClick = onPrevious,
        )
        MaterialText(
            modifier = Modifier.padding(horizontal = labelHorizontalPadding),
            text = label,
            style = VelorTheme.typography.monoCaption.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = VelorTheme.colors.ink,
            maxLines = 1,
        )
        SwitcherButton(description = stringResource(Res.string.month_next), rotation = 0f, onClick = onNext)
    }
}

@Composable
private fun SwitcherButton(
    description: String,
    rotation: Float,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(buttonRadius)
    Box(
        modifier = Modifier
            .size(buttonSize)
            .clip(shape)
            .pointerInteraction(shape = shape)
            .clickable(role = Role.Button, onClick = onClick),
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
        MonthSwitcher(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            label = "DEZ 2026",
            onPrevious = { },
            onNext = { },
        )
    }
}
