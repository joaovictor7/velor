package app.velor.core.router.navkey.dialog

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data class SimpleDialogNavKey(
    val type: SimpleDialogType,
    val dismissButton: SimpleDialogButton? = null,
    val confirmButton: SimpleDialogButton? = null,
) : NavKey
