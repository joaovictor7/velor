package app.velor.core.domain.session

/**
 * The server refused the session. [rejectedToken] is the token that was refused, so the receiver can ignore the event
 * when a newer session already replaced it.
 */
class SessionEvent(val rejectedToken: String? = null) {
    override fun toString() = "SessionEvent"
}
