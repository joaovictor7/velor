package app.velor.core.designsystem.component.badge

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import app.velor.core.designsystem.resources.count_later
import app.velor.core.designsystem.resources.count_overdue
import app.velor.core.designsystem.resources.count_today
import app.velor.core.designsystem.resources.ic_alert
import app.velor.core.designsystem.resources.ic_calendar
import app.velor.core.designsystem.resources.ic_clock
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Pill with the icon of [urgency] and a [count], for summaries of what is overdue, due today and due later. */
@Composable
fun CountBadge(
    modifier: Modifier = Modifier,
    count: Int,
    urgency: DueUrgency,
    description: String? = null,
) {
    val color = urgency.foreground()
    val spoken = description ?: stringResource(
        when (urgency) {
            DueUrgency.Overdue -> Res.string.count_overdue
            DueUrgency.Today -> Res.string.count_today
            DueUrgency.Later -> Res.string.count_later
        },
        count,
    )
    val icon = when (urgency) {
        DueUrgency.Overdue -> Res.drawable.ic_alert
        DueUrgency.Today -> Res.drawable.ic_clock
        DueUrgency.Later -> Res.drawable.ic_calendar
    }
    Row(
        modifier = modifier
            .background(urgency.background(), RoundedCornerShape(VelorTheme.radius.full))
            .padding(horizontal = VelorTheme.spacing.xs, vertical = VelorTheme.spacing.xxs)
            .clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
    ) {
        Icon(
            modifier = Modifier.size(VelorTheme.sizing.iconSm),
            painter = painterResource(icon),
            contentDescription = null,
            tint = color,
        )
        Text(text = count.toString(), variant = TextVariant.MonoSmall, color = color, maxLines = 1)
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Row(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            CountBadge(count = 2, urgency = DueUrgency.Overdue)
            CountBadge(count = 1, urgency = DueUrgency.Today)
            CountBadge(count = 7, urgency = DueUrgency.Later)
        }
    }
}
