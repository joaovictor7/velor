package app.velor.core.router.navkey.tags

import app.velor.core.router.navkey.OngoingWorkNavKey
import kotlinx.serialization.Serializable

@Serializable
data class TagEditNavKey(val tagId: String? = null) : OngoingWorkNavKey
