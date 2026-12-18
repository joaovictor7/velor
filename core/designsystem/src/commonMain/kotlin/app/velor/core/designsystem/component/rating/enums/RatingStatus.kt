package app.velor.core.designsystem.component.rating.enums

import androidx.compose.ui.graphics.Color
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_dislike
import app.velor.core.designsystem.resources.ic_like
import org.jetbrains.compose.resources.DrawableResource

private val like = Color(0xFF2ECC71)
private val dislike = Color(0xFFE74C3C)
private val neutral = Color(0xFF9E9E9E)

enum class RatingStatus(
    val iconId: DrawableResource? = null,
    val iconColor: Color,
) {
    LIKE(Res.drawable.ic_like, like),
    DISLIKE(Res.drawable.ic_dislike, dislike),
    NEUTRAL(iconColor = neutral);

    companion object {
        fun getStatus(rating: Double) = if (rating < 3) {
            DISLIKE
        } else if (rating > 4) {
            LIKE
        } else {
            NEUTRAL
        }
    }
}