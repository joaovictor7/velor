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

    /** Two quick touches on the center of [label] (80 ms apart), the way a double tap lands on a button. */
    protected fun tapTwice(label: String) {
        val node = find(label) ?: error("'$label' not found")
        var target: AccessibilityNodeInfo = node
        var parent: AccessibilityNodeInfo? = node
        repeat(6) {
            if (parent != null && parent!!.isClickable) {
                target = parent!!
                return@repeat
            }
            parent = parent?.parent
        }
        repeat(2) {
            touchCenter(target, settleMs = 80)
        }
        SystemClock.sleep(900)
    }

    /** Visible text fields (`EditText`), top to bottom. */
    private fun fields(): List<AccessibilityNodeInfo> =
        roots().flatMap { (_, root) -> flatten(root) }
            .filter { it.isVisibleToUser && it.className?.toString()?.endsWith("EditText") == true }
            .sortedBy { n -> Rect().also { n.getBoundsInScreen(it) }.top }

    /** Touches the center of the [index]-th visible text field, which focuses it and opens the keyboard. */
    protected fun focusField(index: Int) {
        val node = fields().getOrNull(index) ?: run {
            File(outDir, "nofield-$index.txt").writeText(dumpTree())
            error("text field $index not found")
        }
        touchCenter(node)
    }

    /** Types [text] (plain ASCII; spaces allowed) into the field that has the focus, after clearing it when asked. */
    protected fun type(text: String, clear: Boolean = false) {
        if (clear) {
            shell("input keyevent KEYCODE_MOVE_END")
            shell("input keyevent " + "KEYCODE_DEL ".repeat(50))
        }
        // `input text` drops characters while the keyboard composes; key events injected one by one do not.
        val events = android.view.KeyCharacterMap.load(android.view.KeyCharacterMap.VIRTUAL_KEYBOARD)
            .getEvents(text.toCharArray()).orEmpty()
        events.forEach {
            ua.injectInputEvent(it, true)
            SystemClock.sleep(40)
        }
        SystemClock.sleep(700)
    }

    protected fun typeInto(index: Int, text: String, clear: Boolean = false) {
        focusField(index)
        type(text, clear)
    }

    /** Top of the keyboard window in px, or null while it is closed. */
    private fun imeTop(): Int? = ua.windows.orEmpty()
        .firstOrNull { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_INPUT_METHOD }
        ?.let { Rect().also { r -> it.getBoundsInScreen(r) }.top }

    /** Logs whether the focused field, and the lowest visible clickable of the app, stay above the keyboard. */
    protected fun checkKeyboard(tag: String) {
        SystemClock.sleep(600)
        val top = imeTop()
        val focused = fields().firstOrNull { it.isFocused }
        val fieldBottom = focused?.let { Rect().also { r -> it.getBoundsInScreen(r) }.bottom }
        val clickables = roots().flatMap { (_, root) -> flatten(root) }
            .filter { it.isVisibleToUser && it.isClickable && it.packageName == targetContext.packageName }
            .map { n -> Rect().also { n.getBoundsInScreen(it) } }
            .filter { top != null && it.top < top }
        val lowest = clickables.maxOfOrNull { it.bottom }
        val verdict = when {
            top == null -> "KEYBOARD NOT SHOWN"
            fieldBottom == null -> "NO FOCUSED FIELD"
            fieldBottom <= top -> "field above keyboard"
            else -> "FIELD COVERED"
        }
        log("keyboard[$tag]: imeTop=$top focusedFieldBottom=$fieldBottom lowestVisibleClickableBottom=$lowest -> $verdict")
    }

    protected fun hideKeyboard() {
        shell("input keyevent KEYCODE_BACK")
        SystemClock.sleep(700)
    }

    protected fun showKeyboardWithoutHardware() {
        shell("settings put secure show_ime_with_hard_keyboard 1")
    }

    protected fun rotate(landscape: Boolean) {
        ua.setRotation(
            if (landscape) UiAutomation.ROTATION_FREEZE_90 else UiAutomation.ROTATION_FREEZE_0,
        )
        SystemClock.sleep(1500)
    }

    protected fun unfreezeRotation() {
        ua.setRotation(UiAutomation.ROTATION_UNFREEZE)
        SystemClock.sleep(800)
    }

    /** True when a visible node has exactly [label] as text or description. */
    protected fun visible(label: String) = exists(label)

    /** What the system has resumed, to prove that back from the home tab leaves the app. */
    protected fun resumedActivity(): String =
        shell("dumpsys activity activities").lines().firstOrNull { it.contains("ResumedActivity") }?.trim().orEmpty()

    /** Edge swipe from the left, the gesture navigation of the system (the emulator runs in gesture mode). */
    protected fun backGesture() {
        shell("input swipe 2 640 400 640 250")
        SystemClock.sleep(900)
    }

    private fun touchCenter(target: AccessibilityNodeInfo, settleMs: Long = 900) {
        val bounds = Rect().also { target.getBoundsInScreen(it) }
        val now = SystemClock.uptimeMillis()
        listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP).forEach { action ->
            val event = MotionEvent.obtain(now, SystemClock.uptimeMillis(), action, bounds.exactCenterX(), bounds.exactCenterY(), 0)
            event.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
            ua.injectInputEvent(event, true)
            event.recycle()
        }
        SystemClock.sleep(settleMs)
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
