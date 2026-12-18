package app.velor.core.designsystem.extension

import app.velor.core.network.model.ApiError
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.dialog.SimpleDialogButton
import app.velor.core.router.navkey.dialog.SimpleDialogNavKey
import app.velor.core.router.navkey.dialog.SimpleDialogType

fun Throwable.dialogErrorNavigation(): NavigationModel {
    val type = when (this) {
        is ApiError.Network -> SimpleDialogType.NETWORK_ERROR
        else -> SimpleDialogType.GENERIC_ERROR
    }
    return NavigationModel(SimpleDialogNavKey(type = type, dismissButton = SimpleDialogButton.CLOSE))
}
