package com.lokesh.macrox

import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.LinearLayout

/** Dedicated Permissions screen opened from Settings -> Permissions. */
class PermissionsActivity : Screen() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        rebuild()
    }

    override fun onResume() {
        super.onResume()
        rebuild()
    }

    override fun content() {
        header("Permissions", back = true)
        val own = Uri.parse("package:$packageName")
        val a11yOn = MacroAccessibilityService.isEnabled(this)
        val overlayOn = Settings.canDrawOverlays(this)
        val bankOk = !a11yOn && !overlayOn

        card("Banking & UPI App Safety") {
            entry(
                if (bankOk) "Banking-safe profile active" else "Optional flags enabled",
                if (bankOk) "Accessibility & Overlay are OFF. No backup, no QUERY_ALL_PACKAGES."
                else "Some banking/UPI apps warn if Accessibility or Overlay is ON. Turn them off when banking.",
                label(if (bankOk) "Safe" else "Review", 13f, if (bankOk) SUCCESS else 0xFFFFB74D.toInt(), true)
            ) {}
        }

        card("Optional Permissions") {
            permission(
                "Accessibility (UI Interaction)",
                if (a11yOn) "ON — turn OFF if banking app blocks access" else "OFF (Safe) — for App Launch, Screen Content, UI Click & Screen Off",
                a11yOn,
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            )
            permission(
                "Display over other apps",
                if (overlayOn) "ON — turn OFF if banking app warns" else "OFF (Safe) — for opening apps/links from background",
                overlayOn,
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, own)
            )
            permission(
                "Notifications",
                "For 'Display Notification' & 'Bubble Notification'",
                getSystemService(NotificationManager::class.java).areNotificationsEnabled(),
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            )
            permission(
                "Modify system settings",
                "For brightness",
                Settings.System.canWrite(this@PermissionsActivity),
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, own)
            )
            permission(
                "Do Not Disturb access",
                "For ringer modes",
                getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted,
                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            )
            permission(
                "No battery limit",
                "So macros keep running in background",
                getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName),
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, own)
            )
        }
    }

    private fun LinearLayout.permission(title: String, why: String, given: Boolean, ask: Intent) =
        entry(title, why, label(if (given) "On" else "Allow", 14f, if (given) SECONDARY else CHOSEN, true)) {
            try { startActivity(ask) } catch (_: Exception) {
                showGlassPopup("Open Settings", listOf(PopupEntry("OK") {}))
            }
        }
}
