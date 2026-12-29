package app.velor.core.router.navkey.tags

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data class TagEditNavKey(val tagId: String? = null) : NavKey
