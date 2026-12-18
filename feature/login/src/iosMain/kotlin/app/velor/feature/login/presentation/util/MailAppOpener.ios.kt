package app.velor.feature.login.presentation.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSURL
import platform.UIKit.UIApplication

private const val MAIL_URL = "message://"

@Composable
internal actual fun rememberMailAppOpener(): MailAppOpener? = remember {
    MailAppOpener {
        val url = NSURL.URLWithString(MAIL_URL)
        val application = UIApplication.sharedApplication
        if (url == null || !application.canOpenURL(url)) {
            false
        } else {
            application.openURL(url, emptyMap<Any?, Any>(), null)
            true
        }
    }
}
