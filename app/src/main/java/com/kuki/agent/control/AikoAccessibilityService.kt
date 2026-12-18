package com.kuki.agent.control

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.kuki.agent.core.ScreenElement
import com.kuki.agent.core.ScreenSnapshot
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class AikoAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Idle unless a command is in flight; executor reads the tree on demand.
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            lastForegroundPackage = event.packageName?.toString()
        }
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        if (instance === this) instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun foregroundPackage(): String? =
        rootInActiveWindow?.packageName?.toString() ?: lastForegroundPackage

    fun snapshot(): ScreenSnapshot? {
        val root = rootInActiveWindow ?: return null
        val pkg = root.packageName?.toString() ?: ""
        val label = try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (e: Exception) { pkg }
        val elements = mutableListOf<ScreenElement>()
        var title: String? = null
        fun walk(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 40 || elements.size >= 160) return
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val bounds = Rect().also { node.getBoundsInScreen(it) }
            val isPassword = node.isPassword
            if (!isPassword && (text.isNotEmpty() || desc.isNotEmpty() || node.isEditable)) {
                if (bounds.width() > 0 && bounds.height() > 0) {
                    elements.add(ScreenElement(
                        text = text.take(120), desc = desc.take(120),
                        clickable = node.isClickable, editable = node.isEditable,
                        left = bounds.left, top = bounds.top,
                        right = bounds.right, bottom = bounds.bottom
                    ))
                    // Conversation title heuristic: prominent text near top of a chat app
                    if (title == null && text.isNotEmpty() && bounds.top in 0..420 &&
                        text.length in 2..40 && !node.isEditable) {
                        title = text
                    }
                }
            }
            for (i in 0 until node.childCount) walk(node.getChild(i), depth + 1)
        }
        walk(root, 0)
        return ScreenSnapshot(
            appLabel = label, packageName = pkg,
            elements = elements, conversationTitle = title,
            secureOrEmpty = elements.isEmpty()
        )
    }

    /** Find a node by label: exact text → contains text → content description. */
    fun findNode(label: String): AccessibilityNodeInfo? {
        val root = rootInActiveWindow ?: return null
        val target = label.trim()
        var containsMatch: AccessibilityNodeInfo? = null
        var descMatch: AccessibilityNodeInfo? = null
        fun walk(node: AccessibilityNodeInfo?, depth: Int): AccessibilityNodeInfo? {
            if (node == null || depth > 40) return null
            if (!node.isPassword) {
                val text = node.text?.toString()?.trim().orEmpty()
                val desc = node.contentDescription?.toString()?.trim().orEmpty()
                if (text.equals(target, ignoreCase = true) || desc.equals(target, ignoreCase = true)) {
                    return clickableSelfOrAncestor(node) ?: node
                }
                if (containsMatch == null && text.isNotEmpty() &&
                    text.contains(target, ignoreCase = true)) {
                    containsMatch = clickableSelfOrAncestor(node) ?: node
                }
                if (descMatch == null && desc.isNotEmpty() &&
                    desc.contains(target, ignoreCase = true)) {
                    descMatch = clickableSelfOrAncestor(node) ?: node
                }
            }
            for (i in 0 until node.childCount) {
                walk(node.getChild(i), depth + 1)?.let { return it }
            }
            return null
        }
        return walk(root, 0) ?: containsMatch ?: descMatch
    }

    private fun clickableSelfOrAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var cur: AccessibilityNodeInfo? = node
        var hops = 0
        while (cur != null && hops < 6) {
            if (cur.isClickable && cur.isEnabled) return cur
            cur = cur.parent; hops++
        }
        return null
    }

    fun nodeBounds(node: AccessibilityNodeInfo): Rect = Rect().also { node.getBoundsInScreen(it) }

    fun clickNode(node: AccessibilityNodeInfo): Boolean {
        if (node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        val b = nodeBounds(node)
        return tapAt(b.centerX(), b.centerY())
    }

    fun tapAt(x: Int, y: Int): Boolean {
        val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 60))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    suspend fun swipe(x1: Int, y1: Int, x2: Int, y2: Int, durationMs: Long = 320): Boolean =
        suspendCancellableCoroutine { cont ->
            val path = Path().apply {
                moveTo(x1.toFloat(), y1.toFloat())
                lineTo(x2.toFloat(), y2.toFloat())
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, durationMs))
                .build()
            val ok = dispatchGesture(gesture, object : GestureResultCallback() {
                override fun onCompleted(g: GestureDescription?) {
                    if (cont.isActive) cont.resume(true)
                }
                override fun onCancelled(g: GestureDescription?) {
                    if (cont.isActive) cont.resume(false)
                }
            }, null)
            if (!ok && cont.isActive) cont.resume(false)
        }

    fun findEditable(): AccessibilityNodeInfo? {
        val root = rootInActiveWindow ?: return null
        var fallback: AccessibilityNodeInfo? = null
        fun walk(node: AccessibilityNodeInfo?, depth: Int): AccessibilityNodeInfo? {
            if (node == null || depth > 40) return null
            if (node.isEditable && !node.isPassword && node.isEnabled) {
                if (node.isFocused) return node
                if (fallback == null) fallback = node
            }
            for (i in 0 until node.childCount) {
                walk(node.getChild(i), depth + 1)?.let { return it }
            }
            return null
        }
        return walk(root, 0) ?: fallback
    }

    fun typeText(text: String): Boolean {
        val node = findEditable() ?: return false
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        if (node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) return true
        // Clipboard paste fallback
        return try {
            val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("aiko", text))
            node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        } catch (e: Exception) { false }
    }

    fun scroll(direction: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val forward = direction != "up"
        fun walk(node: AccessibilityNodeInfo?, depth: Int): Boolean {
            if (node == null || depth > 40) return false
            if (node.isScrollable) {
                val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                             else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                if (node.performAction(action)) return true
            }
            for (i in 0 until node.childCount) if (walk(node.getChild(i), depth + 1)) return true
            return false
        }
        return walk(root, 0)
    }

    companion object {
        @Volatile var instance: AikoAccessibilityService? = null
        @Volatile var lastForegroundPackage: String? = null
        fun isRunning(): Boolean = instance != null
    }
}
