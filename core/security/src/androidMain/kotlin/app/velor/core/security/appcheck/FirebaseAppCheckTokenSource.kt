package app.velor.core.security.appcheck

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.tasks.await

internal class FirebaseAppCheckTokenSource(
    private val providerFactory: () -> AppCheckProviderFactory,
) : AppCheckTokenSource {

    private val appCheck by lazy {
        FirebaseAppCheck.getInstance().apply { installAppCheckProviderFactory(providerFactory()) }
    }

    override suspend fun getToken(forceRefresh: Boolean): String = appCheck.getAppCheckToken(forceRefresh).await().token
}
