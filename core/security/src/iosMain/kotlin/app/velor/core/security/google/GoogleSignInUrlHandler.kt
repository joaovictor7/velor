package app.velor.core.security.google

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSURL
import swiftPMImport.Velor.core.core.security.GIDSignIn

/** Hands a URL opened in the app to Google sign-in; returns true only when it was the redirect of a sign-in. */
@OptIn(ExperimentalForeignApi::class)
fun handleGoogleSignInUrl(url: NSURL): Boolean {
    val signIn = GIDSignIn.sharedInstance
    return signIn.configuration != null && signIn.handleURL(url)
}
