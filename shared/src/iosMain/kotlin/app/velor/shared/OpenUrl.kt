package app.velor.shared

import app.velor.core.security.google.handleGoogleSignInUrl
import platform.Foundation.NSURL

fun handleOpenUrl(url: NSURL): Boolean = handleGoogleSignInUrl(url)
