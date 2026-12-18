package app.velor.core.ui.interfaces

interface Intent<IntentReceiver> {
    fun execute(intentReceiver: IntentReceiver)
}