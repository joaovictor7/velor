package app.velor.core.security.appcheck

import app.velor.core.common.provider.FirebaseAvailability
import app.velor.core.domain.provider.AppCheckTokenProvider

internal class AndroidAppCheckTokenProvider(
    private val availability: FirebaseAvailability,
    private val source: AppCheckTokenSource,
) : AppCheckTokenProvider {

    override suspend fun getToken(forceRefresh: Boolean): String? =
        if (availability.isAvailable) source.getToken(forceRefresh) else null
}
