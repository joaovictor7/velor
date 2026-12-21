@file:OptIn(ExperimentalWasmJsInterop::class)
@file:JsModule("firebase/app-check")

package app.velor.core.security.appcheck

import dev.gitlive.firebase.externals.FirebaseApp
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.JsModule
import kotlin.js.JsName
import kotlin.js.Promise

internal external class CustomProvider(options: JsAny) : JsAny

internal external class ReCaptchaEnterpriseProvider(siteKey: String) : JsAny

internal external fun initializeAppCheck(app: FirebaseApp, options: JsAny): JsAny

@JsName("getToken")
internal external fun requestAppCheckToken(appCheck: JsAny, forceRefresh: Boolean): Promise<JsAny?>
