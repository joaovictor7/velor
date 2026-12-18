package app.velor.core.router.navkey.login

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data class SignUpPasswordNavKey(val displayName: String, val email: String) : NavKey
