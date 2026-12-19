package app.velor.core.domain.model.auth

enum class AuthProvider(val id: String) {
    PASSWORD("password"),
    GOOGLE("google.com"),
    FACEBOOK("facebook.com"),
    OTHER(""),
    ;

    companion object {
        fun fromId(id: String): AuthProvider = entries.firstOrNull { it != OTHER && it.id == id } ?: OTHER
    }
}
