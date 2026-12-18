package app.velor.core.designsystem.component.dialog

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.error_alert_dialog_generic_text
import app.velor.core.designsystem.resources.error_alert_dialog_generic_title
import app.velor.core.designsystem.resources.error_alert_dialog_network_text
import app.velor.core.designsystem.resources.error_alert_dialog_network_title
import app.velor.core.designsystem.resources.ic_error_big
import app.velor.core.designsystem.resources.ic_wifi_off
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.router.navkey.dialog.SimpleDialogButton
import app.velor.core.router.navkey.dialog.SimpleDialogNavKey
import app.velor.core.router.navkey.dialog.SimpleDialogType
import app.velor.core.ui.resources.cancel
import app.velor.core.ui.resources.close
import app.velor.core.ui.resources.ok
import app.velor.core.ui.resources.try_again
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.ui.resources.Res as UiRes

@Composable
fun SimpleDialog(
    navKey: SimpleDialogNavKey,
    onConfirm: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    AlertDialog(
        onDismissRequest = { onDismiss?.invoke() },
        icon = { Icon(painter = painterResource(navKey.type.icon), contentDescription = null) },
        iconContentColor = MaterialTheme.colorScheme.error,
        title = { Text(text = stringResource(navKey.type.title)) },
        text = { Text(text = stringResource(navKey.type.text)) },
        dismissButton = navKey.dismissButton?.let {
            {
                Button(
                    text = stringResource(it.text),
                    onClick = { onDismiss?.invoke() }
                )
            }
        },
        confirmButton = {
            navKey.confirmButton?.let {
                Button(
                    text = stringResource(it.text),
                    onClick = { onConfirm?.invoke() }
                )
            }
        }
    )
}

@Composable
@Preview
private fun Preview() {
    VelorTheme {
        SimpleDialog(
            navKey = SimpleDialogNavKey(
                type = SimpleDialogType.GENERIC_ERROR,
                dismissButton = SimpleDialogButton.CLOSE,
            )
        )
    }
}

private val SimpleDialogType.icon: DrawableResource
    get() = when (this) {
        SimpleDialogType.NETWORK_ERROR -> Res.drawable.ic_wifi_off
        SimpleDialogType.GENERIC_ERROR -> Res.drawable.ic_error_big
    }

private val SimpleDialogType.title: StringResource
    get() = when (this) {
        SimpleDialogType.NETWORK_ERROR -> Res.string.error_alert_dialog_network_title
        SimpleDialogType.GENERIC_ERROR -> Res.string.error_alert_dialog_generic_title
    }

private val SimpleDialogType.text: StringResource
    get() = when (this) {
        SimpleDialogType.NETWORK_ERROR -> Res.string.error_alert_dialog_network_text
        SimpleDialogType.GENERIC_ERROR -> Res.string.error_alert_dialog_generic_text
    }

private val SimpleDialogButton.text: StringResource
    get() = when (this) {
        SimpleDialogButton.OK -> UiRes.string.ok
        SimpleDialogButton.CANCEL -> UiRes.string.cancel
        SimpleDialogButton.CLOSE -> UiRes.string.close
        SimpleDialogButton.TRY_AGAIN -> UiRes.string.try_again
    }
