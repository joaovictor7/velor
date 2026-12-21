package app.velor.core.security.appcheck

import app.velor.core.domain.enums.Flavor

internal enum class AppCheckAttestation {
    DEBUG, APP_ATTEST;

    companion object {
        fun of(flavor: Flavor) = if (flavor == Flavor.DEVELOP) DEBUG else APP_ATTEST
    }
}
