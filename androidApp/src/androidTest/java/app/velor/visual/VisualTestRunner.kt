package app.velor.visual

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner

/**
 * Runner of the visual checks: replaces the real application by [VisualTestApplication], which starts the real app
 * graph with a fake session. Lives only in the test APK.
 */
class VisualTestRunner : AndroidJUnitRunner() {

    override fun newApplication(cl: ClassLoader, className: String, context: Context): Application =
        super.newApplication(cl, VisualTestApplication::class.java.name, context)

    /** Removes the database and key of the fictional user before the instrumentation ends. */
    override fun finish(resultCode: Int, results: android.os.Bundle?) {
        runCatching { VisualHarness.cleanup() }
        super.finish(resultCode, results)
    }
}
