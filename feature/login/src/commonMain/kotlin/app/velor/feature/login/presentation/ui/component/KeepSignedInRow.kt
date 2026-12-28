package app.velor.feature.login.presentation.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.velor.core.designsystem.component.field.CheckRow
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_keep_signed_in
import app.velor.feature.login.resources.login_keep_signed_in_hint
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun KeepSignedInRow(
    modifier: Modifier = Modifier,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    CheckRow(
        modifier = modifier,
        text = stringResource(Res.string.login_keep_signed_in),
        hint = stringResource(Res.string.login_keep_signed_in_hint),
        checked = checked,
        enabled = enabled,
        onCheckedChange = onCheckedChange,
    )
}
