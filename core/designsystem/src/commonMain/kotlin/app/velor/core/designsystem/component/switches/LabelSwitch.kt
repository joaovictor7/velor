package app.velor.core.designsystem.component.switches

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import app.velor.core.designsystem.component.switches.enums.SwitchType
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun LabelSwitch(
    modifier: Modifier = Modifier,
    labelText: String,
    checked: Boolean,
    enable: Boolean = true,
    switchType: SwitchType? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    LabelSwitch(
        modifier = modifier,
        labelText = labelText,
        checked = checked,
        enable = enable,
        switchType = switchType,
        onCheckedChange = onCheckedChange
    )
}

@Composable
fun LabelSwitch(
    modifier: Modifier = Modifier,
    labelTextId: StringResource,
    checked: Boolean,
    enable: Boolean = true,
    switchType: SwitchType? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    LabelSwitch(
        modifier = modifier,
        labelText = stringResource(labelTextId),
        checked = checked,
        enable = enable,
        switchType = switchType,
        onCheckedChange = onCheckedChange
    )
}

@Composable
fun LabelSwitch(
    modifier: Modifier = Modifier,
    labelText: AnnotatedString,
    checked: Boolean,
    enable: Boolean = true,
    switchType: SwitchType? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = labelText,
            style = MaterialTheme.typography.bodyMedium
        )
        ThumbSwitch(
            checked = checked,
            enable = enable,
            type = switchType,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
@Preview
private fun Preview() {
    VelorTheme {
        LabelSwitch(labelText = "Teste", checked = true) { }
    }
}