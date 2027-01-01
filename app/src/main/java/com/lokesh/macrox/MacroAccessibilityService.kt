package com.lokesh.macrox

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import org.json.JSONObject

/**
 * Strictly OPTIONAL Accessibility service powering:
 * - Application Launched/Closed (TRG_APP_LAUNCHED)
 * - Popup Message (TRG_POPUP_MESSAGE)
 * - Screen Content (TRG_SCREEN_CONTENT)
 * - UI Click (TRG_UI_CLICK)
 * - Coordinate click & Screen Off actions
 *
 * Off by default. Leave OFF if you use banking/UPI apps that warn about Accessibility services.
 */
class MacroAccessibilityService : AccessibilityService() {
    private var lastScreenScanMs = 0L
    private var lastPopupKey = ""
    private var lastPopupMs = 0L
    private val screenMatchState = mutableMapOf<String, Boolean>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !Store.running(this)) return
        val pkg = event.packageName?.toString().orEmpty()
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if (pkg.isNotEmpty() && pkg != packageName && pkg != "com.android.systemui") {
                    val prev = lastForegroundPkg
                    if (prev != pkg) {
                        lastForegroundPkg = pkg
                        if (prev.isNotEmpty()) fireAppEvent(prev, "closed")
                        fireAppEvent(pkg, "launched")
                    }
                }
                checkPopupMessage(event, pkg)
                checkScreenContentThrottled(pkg)
            }
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                checkPopupMessage(event, pkg)
                checkScreenContentThrottled(pkg)
            }
            AccessibilityEvent.TYPE_VIEW_CLICKED -> fireUiClick(event, pkg, isLong = false)
            AccessibilityEvent.TYPE_VIEW_LONG_CLICKED -> fireUiClick(event, pkg, isLong = true)
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun parseApps(obj: JSONObject): Set<String> {
        val arr = obj.optJSONArray("apps") ?: return emptySet()
        val set = mutableSetOf<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i)
            if (s.isNotBlank()) set.add(s)
        }
        return set
    }

    private fun matchesApp(obj: JSONObject, pkg: String): Boolean {
        val apps = parseApps(obj)
        return apps.isEmpty() || pkg in apps
    }

    private fun matchesText(
        candidate: String,
        pattern: String,
        exact: Boolean,
        useRegex: Boolean,
        caseInsensitive: Boolean,
    ): Boolean {
        if (pattern.isEmpty()) return false
        return if (useRegex) {
            val opts = if (caseInsensitive) setOf(RegexOption.IGNORE_CASE) else emptySet()
            try {
                val re = Regex(pattern, opts)
                if (exact) re.matches(candidate) else re.containsMatchIn(candidate)
            } catch (_: Exception) {
                false
            }
        } else if (pattern.contains('*')) {
            val escaped = Regex.escape(pattern).replace("\\*", ".*")
            val opts = if (caseInsensitive) setOf(RegexOption.IGNORE_CASE) else emptySet()
            val full = if (exact) "^$escaped$" else escaped
            Regex(full, opts).containsMatchIn(candidate)
        } else {
            if (exact) candidate.equals(pattern, ignoreCase = caseInsensitive)
            else candidate.contains(pattern, ignoreCase = caseInsensitive)
        }
    }

    private fun fireAppEvent(pkg: String, mode: String) {
        Engine.fireByType(this, "TRG_APP_LAUNCHED") { item ->
            val obj = try { JSONObject(item.value) } catch (_: Exception) { return@fireByType false }
            obj.optString("mode", "launched") == mode && matchesApp(obj, pkg)
        }
    }

    private fun isMacroxForeground(eventPkg: String): Boolean =
        eventPkg == packageName || lastForegroundPkg == packageName

    private fun checkPopupMessage(event: AccessibilityEvent, pkg: String) {
        if (isMacroxForeground(pkg)) return
        val eventText = event.text?.joinToString(" ")?.trim().orEmpty()
        if (eventText.isEmpty()) return
        val now = System.currentTimeMillis()
        if (eventText == lastPopupKey && now - lastPopupMs < 1500L) return
        var matchedAny = false
        Engine.fireByType(this, "TRG_POPUP_MESSAGE") { item ->
            val obj = try { JSONObject(item.value) } catch (_: Exception) { return@fireByType false }
            if (!matchesApp(obj, pkg)) return@fireByType false
            val query = Engine.resolveMagicText(this, null, obj.optString("text"))
            val exact = obj.optString("match", "contains") == "exact"
            val ok = matchesText(eventText, query, exact, obj.optBoolean("regex"), obj.optBoolean("ci", true))
            if (ok) matchedAny = true
            ok
        }
        if (matchedAny) {
            lastPopupKey = eventText
            lastPopupMs = now
        }
    }

    private fun checkScreenContentThrottled(pkg: String) {
        if (isMacroxForeground(pkg)) return
        val now = System.currentTimeMillis()
        val interval = Store.readScreenUpdateRateMs(this).coerceAtLeast(100L)
        if (now - lastScreenScanMs < interval) return
        lastScreenScanMs = now

        val macros = Store.load(this).filter { m ->
            m.enabled && m.triggers.any { it.enabled && it.type == "TRG_SCREEN_CONTENT" }
        }
        if (macros.isEmpty()) return

        val root = rootInActiveWindow ?: return
        val texts = mutableListOf<String>()
        collectNodeTexts(root, texts, 0)
        if (texts.isEmpty()) return

        macros.forEach { macro ->
            macro.triggers.forEachIndexed { idx, item ->
                if (!item.enabled || item.type != "TRG_SCREEN_CONTENT") return@forEachIndexed
                val obj = try { JSONObject(item.value) } catch (_: Exception) { return@forEachIndexed }
                if (!matchesApp(obj, pkg)) return@forEachIndexed
                val query = Engine.resolveMagicText(this, macro, obj.optString("text"))
                val exact = obj.optString("match", "contains") == "exact"
                val regex = obj.optBoolean("regex")
                val ci = obj.optBoolean("ci", true)
                val wantOn = obj.optString("state", "on") == "on"
                val present = texts.any { matchesText(it, query, exact, regex, ci) }
                val key = "${macro.id}:$idx"
                val wasPresent = screenMatchState[key] ?: false
                screenMatchState[key] = present
                val shouldFire = if (wantOn) (!wasPresent && present) else (wasPresent && !present)
                if (shouldFire && item.constraints.all { Engine.holdsCheck(this, it) }) {
                    Engine.run(this, macro)
                }
            }
        }
    }

    private fun collectNodeTexts(node: AccessibilityNodeInfo?, out: MutableList<String>, depth: Int) {
        if (node == null || depth > 18 || out.size > 250) return
        node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add(it) }
        node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add(it) }
        for (i in 0 until node.childCount) {
            collectNodeTexts(node.getChild(i), out, depth + 1)
        }
    }

    private fun fireUiClick(event: AccessibilityEvent, pkg: String, isLong: Boolean) {
        if (isMacroxForeground(pkg)) return
        val label = event.text?.joinToString(" ")?.trim().orEmpty()
        val desc = event.contentDescription?.toString()?.trim().orEmpty()
        val nodeText = event.source?.text?.toString()?.trim().orEmpty()
        val nodeDesc = event.source?.contentDescription?.toString()?.trim().orEmpty()
        Engine.fireByType(this, "TRG_UI_CLICK") { item ->
            val obj = try { JSONObject(item.value) } catch (_: Exception) { return@fireByType false }
            val wantLong = obj.optString("clickType", "click") == "long"
            if (wantLong != isLong) return@fireByType false
            if (!matchesApp(obj, pkg)) return@fireByType false
            val query = Engine.resolveMagicText(this, null, obj.optString("text"))
            val regex = obj.optBoolean("regex")
            val ci = obj.optBoolean("ci", true)
            val includeDesc = obj.optBoolean("desc", true)
            val candidates = buildList {
                if (label.isNotEmpty()) add(label)
                if (nodeText.isNotEmpty()) add(nodeText)
                if (includeDesc && desc.isNotEmpty()) add(desc)
                if (includeDesc && nodeDesc.isNotEmpty()) add(nodeDesc)
            }
            candidates.any { matchesText(it, query, exact = false, useRegex = regex, caseInsensitive = ci) }
        }
    }

    companion object {
        @Volatile
        private var instance: MacroAccessibilityService? = null

        @Volatile
        var lastForegroundPkg: String = ""
            private set

        fun isEnabled(c: Context): Boolean {
            if (instance != null) return true
            val enabled = Settings.Secure.getString(
                c.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val target = "${c.packageName}/${MacroAccessibilityService::class.java.name}"
            val shortTarget = "${c.packageName}/.${MacroAccessibilityService::class.java.simpleName}"
            return enabled.split(':').any { it.equals(target, true) || it.equals(shortTarget, true) }
        }

        fun hasAnyAccessibilityEnabled(c: Context): Boolean {
            val enabled = Settings.Secure.getString(
                c.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
            return !enabled.isNullOrBlank()
        }

        fun click(x: Float, y: Float): Boolean {
            val service = instance ?: return false
            val path = Path().apply { moveTo(x, y) }
            val stroke = GestureDescription.StrokeDescription(path, 0L, 60L)
            return service.dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
        }

        fun lockScreen(): Boolean {
            val service = instance ?: return false
            return if (Build.VERSION.SDK_INT >= 28) {
                service.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            } else {
                false
            }
        }
    }
}
