package com.lokesh.macrox

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * Strictly OPTIONAL Accessibility service for UI Interaction coordinate clicks and Screen Off.
 * Off by default. Uses canRetrieveWindowContent="false" (gestures + global actions only)
 * and should remain OFF on devices where banking/UPI apps warn about Accessibility services.
 */
class MacroAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instance: MacroAccessibilityService? = null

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
