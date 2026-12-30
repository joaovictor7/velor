package app.velor.core.ui.notification

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleResumeEffect

private const val STORE_NAME = "velor_notification_permission"
private const val REQUESTED_KEY = "requested"

private class AndroidNotificationPermission(
    private val context: Context,
    private val activity: Activity?,
) : NotificationPermission {

    lateinit var launcher: ActivityResultLauncher<String>

    private val store = context.getSharedPreferences(STORE_NAME, Context.MODE_PRIVATE)

    override var status by mutableStateOf(read())
        private set

    fun refresh() {
        status = read()
    }

    override fun request() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && canPrompt()) {
            store.edit { putBoolean(REQUESTED_KEY, true) }
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openSettings()
        }
    }

    override fun openSettings() {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private fun read(): NotificationPermissionStatus {
        val enabled = context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        return when {
            enabled -> NotificationPermissionStatus.GRANTED
            isMissingRuntimePermission() && !store.getBoolean(REQUESTED_KEY, false) ->
                NotificationPermissionStatus.NOT_REQUESTED
            else -> NotificationPermissionStatus.DENIED
        }
    }

    private fun isMissingRuntimePermission() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    private fun canPrompt(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !isMissingRuntimePermission()) return false
        return !store.getBoolean(REQUESTED_KEY, false) ||
            activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true
    }
}

@Composable
actual fun rememberNotificationPermission(): NotificationPermission {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val permission = remember(context, activity) { AndroidNotificationPermission(context, activity) }
    permission.launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permission.refresh()
    }
    LifecycleResumeEffect(permission) {
        permission.refresh()
        onPauseOrDispose {}
    }
    return permission
}
