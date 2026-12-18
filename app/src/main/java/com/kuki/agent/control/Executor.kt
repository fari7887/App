package com.kuki.agent.control

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.kuki.agent.core.AikoAction
import com.kuki.agent.core.JournalEntry
import com.kuki.agent.core.Risk
import com.kuki.agent.core.Safety
import kotlinx.coroutines.delay

data class StepResult(val ok: Boolean, val detail: String = "")

class ActionExecutor(private val context: Context) {

    @Volatile var stopRequested: Boolean = false
    private val executedIndexes = mutableSetOf<Int>()

    fun requestStop() { stopRequested = true }
    fun reset() { stopRequested = false; executedIndexes.clear() }

    private fun isLocked(): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        return km.isKeyguardLocked || km.isDeviceLocked
    }

    /**
     * Execute a plan sequentially with verification.
     * expectedPackage: package the plan was made for (null = any, e.g. starts with open_app).
     * onStep: called after each action with journal entry.
     * Returns result string: Done | Failed | Stopped
     */
    suspend fun execute(
        actions: List<AikoAction>,
        risk: Risk,
        expectedPackage: String?,
        onStep: (JournalEntry) -> Unit
    ): String {
        var expected = expectedPackage
        for ((index, action) in actions.withIndex()) {
            if (stopRequested) return "Stopped"
            if (index in executedIndexes) continue // at-most-once per index
            if (isLocked()) {
                onStep(JournalEntry(index, action.describe(), false,
                    "Phone locked — nothing executed."))
                return "Failed"
            }
            val isFinal = index == actions.lastIndex
            val result = executeOne(action, risk, expected, isFinal)
            executedIndexes.add(index)
            onStep(JournalEntry(index, action.describe(), result.ok, result.detail))
            if (!result.ok) return "Failed"
            if (action.type == "open_app") {
                expected = resolvePackage(action.name ?: "")
                delay(700)
            } else {
                delay(450)
            }
            if (stopRequested) return "Stopped"
        }
        return "Done"
    }

    private suspend fun executeOne(action: AikoAction, risk: Risk,
                                   expectedPackage: String?, isFinal: Boolean): StepResult {
        val service = AikoAccessibilityService.instance
        return when (action.type) {
            "wait" -> { delay(action.ms ?: 500); StepResult(true) }
            "open_app" -> openApp(action.name ?: "")
            "back" -> global(service, AccessibilityService.GLOBAL_ACTION_BACK, "back")
            "home" -> global(service, AccessibilityService.GLOBAL_ACTION_HOME, "home")
            "recents" -> global(service, AccessibilityService.GLOBAL_ACTION_RECENTS, "recents")
            "notifications" -> global(service, AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS, "notifications")
            "scroll" -> scroll(action.direction ?: "down")
            "type" -> type(action.text ?: "", expectedPackage)
            "tap_text" -> tapText(action.text ?: "", risk, expectedPackage, isFinal)
            "tap" -> tapCoords(action.x ?: -1, action.y ?: -1, risk, expectedPackage)
            else -> StepResult(false, "Unknown action.")
        }
    }

    private fun global(service: AikoAccessibilityService?, action: Int, name: String): StepResult {
        if (service == null) return StepResult(false, "Aiko Controls are off.")
        return if (service.performGlobalAction(action)) StepResult(true)
               else StepResult(false, "Couldn't $name.")
    }

    fun resolvePackage(appName: String): String? {
        val pm = context.packageManager
        val query = appName.trim().lowercase()
        if (query.isEmpty()) return null
        val apps = try {
            pm.getInstalledApplications(PackageManager.GET_META_DATA)
        } catch (e: Exception) { emptyList() }
        var contains: String? = null
        for (ai in apps) {
            if (pm.getLaunchIntentForPackage(ai.packageName) == null) continue
            val label = pm.getApplicationLabel(ai).toString().lowercase()
            if (label == query) return ai.packageName
            if (contains == null && label.contains(query)) contains = ai.packageName
            if (ai.packageName.lowercase().endsWith(".$query")) contains = ai.packageName
        }
        return contains
    }

    fun closestApps(appName: String): List<String> {
        val pm = context.packageManager
        val query = appName.trim().lowercase()
        return try {
            pm.getInstalledApplications(0)
                .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
                .map { pm.getApplicationLabel(it).toString() }
                .filter { it.lowercase().contains(query.take(3)) }
                .distinct().take(4)
        } catch (e: Exception) { emptyList() }
    }

    private fun openApp(name: String): StepResult {
        if (name.isBlank()) return StepResult(false, "No app name given.")
        val pkg = resolvePackage(name)
            ?: return StepResult(false, "I couldn't find an app called $name.")
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            ?: return StepResult(false, "I couldn't open $name.")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent); StepResult(true)
        } catch (e: Exception) { StepResult(false, "I couldn't open $name.") }
    }

    private suspend fun scroll(direction: String): StepResult {
        val service = AikoAccessibilityService.instance
            ?: return StepResult(false, "Aiko Controls are off.")
        if (service.scroll(direction)) return StepResult(true)
        // Swipe fallback
        val metrics = context.resources.displayMetrics
        val cx = metrics.widthPixels / 2
        val h = metrics.heightPixels
        val ok = if (direction == "up")
            service.swipe(cx, (h * 0.32).toInt(), cx, (h * 0.72).toInt())
        else
            service.swipe(cx, (h * 0.72).toInt(), cx, (h * 0.32).toInt())
        return if (ok) StepResult(true) else StepResult(false, "Couldn't scroll.")
    }

    private fun checkExpectedApp(expectedPackage: String?): StepResult? {
        if (expectedPackage.isNullOrBlank()) return null
        val service = AikoAccessibilityService.instance ?: return null
        val fg = service.foregroundPackage() ?: return null
        // Our own package is fine before open_app lands; system UI is transient.
        if (fg == expectedPackage || fg == context.packageName ||
            fg == "com.android.systemui") return null
        return StepResult(false, "The screen changed — I stopped to be safe.")
    }

    private fun type(text: String, expectedPackage: String?): StepResult {
        val service = AikoAccessibilityService.instance
            ?: return StepResult(false, "Aiko Controls are off.")
        checkExpectedApp(expectedPackage)?.let { return it }
        val snap = service.snapshot()
        if (snap != null && snap.secureOrEmpty && snap.packageName != context.packageName) {
            return StepResult(false, "That screen is protected, so I stopped.")
        }
        return if (service.typeText(text)) StepResult(true)
               else StepResult(false, "I couldn't find a text field to type in.")
    }

    private suspend fun tapText(label: String, risk: Risk,
                                expectedPackage: String?, isFinal: Boolean): StepResult {
        val service = AikoAccessibilityService.instance
            ?: return StepResult(false, "Aiko Controls are off.")
        if (label.isBlank()) return StepResult(false, "No label to tap.")
        // Retry lookup once after 800ms (screen may be settling)
        var node = service.findNode(label)
        if (node == null) {
            delay(800)
            if (stopRequested) return StepResult(false, "Stopped.")
            node = service.findNode(label)
        }
        if (node == null) return StepResult(false, "I couldn't find '$label' on screen.")
        checkExpectedApp(expectedPackage)?.let { return it }
        val bounds = service.nodeBounds(node)
        val metrics = context.resources.displayMetrics
        if (bounds.width() <= 0 || bounds.height() <= 0 ||
            bounds.centerX() !in 0..metrics.widthPixels ||
            bounds.centerY() !in 0..metrics.heightPixels) {
            return StepResult(false, "'$label' isn't visible, so I didn't tap it.")
        }
        // Final side-effect tap: re-verify label + stop flag right before dispatch
        if (isFinal && risk != Risk.SAFE) {
            if (stopRequested) return StepResult(false, "Stopped.")
            if (isLocked()) return StepResult(false, "Phone locked — nothing executed.")
            val fresh = service.findNode(label)
                ?: return StepResult(false, "The screen changed — I stopped to be safe.")
            return if (service.clickNode(fresh)) StepResult(true)
                   else StepResult(false, "Couldn't tap '$label'.")
        }
        return if (service.clickNode(node)) StepResult(true)
               else StepResult(false, "Couldn't tap '$label'.")
    }

    private fun tapCoords(x: Int, y: Int, risk: Risk, expectedPackage: String?): StepResult {
        if (risk != Risk.SAFE) {
            return StepResult(false, "Coordinate taps aren't allowed for this kind of plan.")
        }
        val service = AikoAccessibilityService.instance
            ?: return StepResult(false, "Aiko Controls are off.")
        checkExpectedApp(expectedPackage)?.let { return it }
        val snap = service.snapshot()
            ?: return StepResult(false, "I couldn't read the screen, so I didn't tap.")
        val target = snap.elements.firstOrNull {
            it.clickable && x in it.left..it.right && y in it.top..it.bottom
        } ?: return StepResult(false, "Nothing tappable there, so I didn't tap blind.")
        val cx = (target.left + target.right) / 2
        val cy = (target.top + target.bottom) / 2
        return if (service.tapAt(cx, cy)) StepResult(true)
               else StepResult(false, "Couldn't tap there.")
    }
}
