package app.velor.core.designsystem.component.button

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_back
import app.velor.core.designsystem.resources.toolbar_back_button_content_description
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.rememberDebouncedClick
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun BackButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val onBackPress = rememberDebouncedClick(onClick = onClick)
    IconButton(onClick = onBackPress) {
        Icon(
            modifier = modifier,
            painter = painterResource(Res.drawable.ic_back),
            contentDescription = stringResource(Res.string.toolbar_back_button_content_description)
        )
    }
}

@Composable
@Preview
private fun Preview() {
    VelorTheme {
        BackButton { }
    }
}
