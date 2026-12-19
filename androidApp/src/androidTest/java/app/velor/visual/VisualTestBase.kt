package app.velor.visual

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.UiAutomation
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import app.velor.core.domain.enums.Theme
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.repository.AppPreferencesRepository
import app.velor.presentation.ui.main.MainActivity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.koin.core.Koin
import java.io.File
import java.io.FileOutputStream

/**
 * Base of the visual checks of the signed-in app. Launches the real [MainActivity] over the real graph (database,
 * preferences, shell, features) with the fake session of [VisualHarness], and offers what a block needs to add its
 * screens: [launch], [tap], [waitFor], [shot] (PNG of the whole screen plus a dump of the accessibility tree),
 * [setTheme], [setHideValues], [seed] and [log]. Output goes to the private files of the app under test
 * (`files/visual-shots/<folder>`; the instrumentation runs with the uid of the app), pulled with `run-as`.
 */
abstract class VisualTestBase(private val folder: String = "bloco3") {

    protected val instrumentation = InstrumentationRegistry.getInstrumentation()
    protected val ua: UiAutomation = instrumentation.uiAutomation.also {
        // Without "not important views" the tree is the merged one that TalkBack reads (labels on the clickable node).
        it.serviceInfo = it.serviceInfo.apply {
            flags = (flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS) and
                AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS.inv()
        }
    }
    protected val targetContext = instrumentation.targetContext
    protected var scenario: ActivityScenario<MainActivity>? = null
    private val density = targetContext.resources.displayMetrics.density
    private val outDir = File(instrumentation.targetContext.filesDir, "visual-shots/$folder").also { it.mkdirs() }

    @Before
    fun resetEnvironment() {
        VisualHarness.useRealStorage()
        VisualHarness.auth.signInLocal()
        VisualHarness.awaitRealState { it == FinanceStorageState.Ready }
        setTheme(Theme.LIGHT)
        setHideValues(false)
        shell("settings put system font_scale 1.0")
        log("locale: " + shell("cmd locale set-app-locales ${targetContext.packageName} --locales pt-BR").trim())
    }

    @After
    fun restoreEnvironment() {
        scenario?.close()
        scenario = null
        shell("settings put system font_scale 1.0")
        shell("cmd locale set-app-locales ${targetContext.packageName} --locales \"\"")
        setTheme(Theme.AUTO)
        setHideValues(false)
    }

    protected fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    protected fun setTheme(theme: Theme) = runBlocking { prefs().setTheme(theme) }

    protected fun setHideValues(hidden: Boolean) = runBlocking { prefs().setHideValues(hidden) }

    protected fun setFontScale(scale: Float) {
        shell("settings put system font_scale $scale")
    }

    /** Runs [block] with the real graph once the database of the fictional user is ready. */
    protected fun seed(block: suspend Koin.() -> Unit) {
        VisualHarness.awaitRealState { it == FinanceStorageState.Ready }
        runBlocking { VisualHarness.koin().block() }
    }

    private fun prefs() = VisualHarness.koin().get<AppPreferencesRepository>()

    protected fun shell(command: String): String =
        ua.executeShellCommand(command).use { ParcelFileDescriptor.AutoCloseInputStream(it).readBytes().decodeToString() }

    protected fun log(line: String) {
        File(outDir, "log.txt").appendText(line + "\n")
    }

    protected fun back() {
        ua.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
        SystemClock.sleep(800)
    }

    /** Saves `<name>.png` (whole screen, with system bars and dialogs) and `<name>.txt` (accessibility tree). */
    protected fun shot(name: String) {
        SystemClock.sleep(1000)
        val bitmap = ua.takeScreenshot() ?: error("no screenshot")
        FileOutputStream(File(outDir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        File(outDir, "$name.txt").writeText(dumpTree())
    }

    protected fun exists(label: String) = find(label) != null

    protected fun waitFor(label: String, timeoutMs: Long = 20_000) {
        val end = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < end) {
            if (exists(label)) return
            SystemClock.sleep(250)
        }
        File(outDir, "timeout-${label.replace(' ', '_')}.txt").writeText(dumpTree())
        error("'$label' did not appear")
    }

    /** Touches the center of [label] (its clickable ancestor when there is one), like a finger would. */
    protected fun tap(label: String) {
        val node = find(label) ?: run {
            File(outDir, "notfound-${label.replace(' ', '_')}.txt").writeText(dumpTree())
            error("'$label' not found")
        }
        var target: AccessibilityNodeInfo = node
        var parent: AccessibilityNodeInfo? = node
        repeat(6) {
            if (parent != null && parent!!.isClickable) {
                target = parent!!
                return@repeat
            }
            parent = parent?.parent
        }
        val bounds = Rect().also { target.getBoundsInScreen(it) }
        val now = SystemClock.uptimeMillis()
        listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP).forEach { action ->
            val event = MotionEvent.obtain(now, SystemClock.uptimeMillis(), action, bounds.exactCenterX(), bounds.exactCenterY(), 0)
            event.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
            ua.injectInputEvent(event, true)
            event.recycle()
        }
        SystemClock.sleep(900)
    }

    protected fun isSelected(label: String): Boolean? = find(label)?.let { node ->
        var current: AccessibilityNodeInfo? = node
        repeat(8) {
            if (current?.isSelected == true) return true
            current = current?.parent
        }
        false
    }

    private fun roots(): List<Pair<String, AccessibilityNodeInfo>> {
        ua.clearCache()
        val windows = ua.windows.orEmpty()
        val fromWindows = windows.sortedByDescending { it.layer }.mapNotNull { window ->
            window.root?.takeIf { it.packageName == targetContext.packageName }
                ?.let { "window type=${window.type} layer=${window.layer} title=${window.title}" to it }
        }
        return fromWindows.ifEmpty { listOfNotNull(ua.rootInActiveWindow?.let { "active" to it }) }
    }

    private fun find(label: String): AccessibilityNodeInfo? {
        val all = roots().flatMap { (_, root) -> flatten(root) }.filter { it.isVisibleToUser }
        fun labels(n: AccessibilityNodeInfo) = listOfNotNull(n.text?.toString(), n.contentDescription?.toString())
        return all.firstOrNull { n -> labels(n).any { it == label } }
            ?: all.firstOrNull { n -> labels(n).any { it.contains(label, ignoreCase = true) } }
    }

    private fun flatten(node: AccessibilityNodeInfo): List<AccessibilityNodeInfo> =
        listOf(node) + (0 until node.childCount).mapNotNull { node.getChild(it) }.flatMap { flatten(it) }

    private fun dumpTree(): String = buildString {
        appendLine("density=$density (1dp = $density px)")
        roots().forEach { (title, root) ->
            appendLine("== $title")
            dump(root, 0, this)
        }
    }

    private fun dump(node: AccessibilityNodeInfo, depth: Int, out: StringBuilder) {
        val text = node.text?.toString()
        val description = node.contentDescription?.toString()
        val state = node.stateDescription?.toString()
        val interesting = text != null || description != null || state != null || node.isClickable || node.isCheckable ||
            node.isSelected || node.roleDescription() != null
        var next = depth
        if (interesting) {
            val bounds = Rect().also { node.getBoundsInScreen(it) }
            val widthDp = (bounds.width() / density).toInt()
            val heightDp = (bounds.height() / density).toInt()
            val small = node.isClickable && (widthDp < 48 || heightDp < 48)
            out.append("  ".repeat(depth)).append(node.className?.toString()?.substringAfterLast('.'))
            text?.let { out.append(" text='$it'") }
            description?.let { out.append(" desc='$it'") }
            state?.let { out.append(" state='$it'") }
            node.roleDescription()?.let { out.append(" role=$it") }
            if (node.isClickable) out.append(" CLICK")
            if (node.isCheckable) out.append(" checkable checked=${node.isChecked}")
            if (node.isSelected) out.append(" SELECTED")
            if (!node.isEnabled) out.append(" DISABLED")
            if (!node.isVisibleToUser) out.append(" HIDDEN")
            out.append(" [${bounds.left},${bounds.top} ${widthDp}x${heightDp}dp]")
            if (small) out.append(" SMALL_TARGET")
            out.appendLine()
            next++
        }
        for (i in 0 until node.childCount) node.getChild(i)?.let { dump(it, next, out) }
    }

    private fun AccessibilityNodeInfo.roleDescription(): String? =
        extras?.getCharSequence("AccessibilityNodeInfo.roleDescription")?.toString()
}
