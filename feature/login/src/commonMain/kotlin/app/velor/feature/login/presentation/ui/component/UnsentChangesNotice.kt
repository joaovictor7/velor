package app.velor.feature.login.presentation.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_notice_unsent_changes
import org.jetbrains.compose.resources.pluralStringResource

@Composable
internal fun UnsentChangesNotice(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    Text(
        modifier = modifier,
        text = pluralStringResource(Res.plurals.login_notice_unsent_changes, count, count),
        variant = TextVariant.BodySmall,
        color = VelorTheme.colors.muted,
    )
}
