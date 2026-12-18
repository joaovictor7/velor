package app.velor.feature.login.presentation.util

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun rememberMailAppOpener(): MailAppOpener? {
    val context = LocalContext.current
    return remember(context) {
        MailAppOpener {
            val intent = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_APP_EMAIL)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                true
            } catch (ignored: ActivityNotFoundException) {
                false
            }
        }
    }
}
