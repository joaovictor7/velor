package app.velor.core.designsystem.component.badge

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.badge.enums.DueUrgency
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.due_day_description
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

private val badgeSize = VelorTheme.sizing.controlSm

/** Square with the due day and the abbreviated [month]; the colour and the spoken text follow [urgency]. */
@Composable
fun DueDayBadge(
    modifier: Modifier = Modifier,
    day: Int,
    month: String,
    urgency: DueUrgency = DueUrgency.Later,
    income: Boolean = false,
    description: String? = null,
) {
    val color = if (urgency == DueUrgency.Later) VelorTheme.colors.ink else urgency.foreground()
    val date = stringResource(Res.string.due_day_description, day.toString(), month)
    val spoken = description ?: "$date, ${urgency.label(income)}"
    Column(
        modifier = modifier
            .defaultMinSize(minWidth = badgeSize, minHeight = badgeSize)
            .background(urgency.background(), RoundedCornerShape(VelorTheme.radius.medium))
            .padding(horizontal = VelorTheme.spacing.xxs, vertical = VelorTheme.spacing.xxs)
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = day.toString(), variant = TextVariant.MonoCaption, color = color, maxLines = 1)
        Text(text = month, variant = TextVariant.MonoSmall, color = urgency.foreground(), maxLines = 1)
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Row(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            DueDayBadge(day = 12, month = "dez", urgency = DueUrgency.Overdue)
            DueDayBadge(day = 18, month = "dez", urgency = DueUrgency.Today)
            DueDayBadge(day = 25, month = "dez")
        }
    }
}
