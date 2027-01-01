package com.lokesh.macrox

import android.Manifest
import android.app.AlertDialog
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout

class MainActivity : Screen() {
    private var tab = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tab = savedInstanceState?.getInt("tab") ?: 0
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", tab)
    }

    override fun onResume() {
        super.onResume()
        MacroService.sync(this)
        rebuild()
    }

    override fun content() = when (tab) {
        0 -> macros()
        1 -> log()
        else -> settings()
    }

    private fun macros() {
        header("Macros")
        val all = Store.load(this)
        if (all.isEmpty()) card { note("No macros yet. A macro does its actions when one of its triggers happens.") }
        else card {
            all.forEach { m ->
                val triggers = m.triggers.joinToString(", ") { describe(it, Trigger.values().firstOrNull { t -> t.name == it.type }?.title) }
                entry(m.name, triggers, switch(m.enabled) { on ->
                    m.enabled = on
                    Store.put(this@MainActivity, m)
                    MacroService.schedule(this@MainActivity)
                }) { edit(m.id) }
            }
        }
        list.addSpaced(button("+  New macro", primary = true) { edit(0) }, 16)
    }

    private fun edit(id: Long) = startActivity(Intent(this, EditActivity::class.java).putExtra("id", id))

    private fun log() {
        header("Log")
        val lines = Store.log(this)
        card { if (lines.isEmpty()) note("Nothing has run yet.") else lines.forEach { note(it) } }
        if (lines.isNotEmpty()) list.addSpaced(button("Clear log") { Store.clearLog(this); rebuild() }, 16)
    }

    private fun settings() {
        header("Settings")
        card {
            entry("Macrox is on", "Turn off to stop every macro", switch(Store.running(this@MainActivity)) {
                Store.setRunning(this@MainActivity, it)
                MacroService.sync(this@MainActivity)
            }) {}
        }
        val own = Uri.parse("package:$packageName")
        val a11yOn = MacroAccessibilityService.isEnabled(this@MainActivity)
        val overlayOn = Settings.canDrawOverlays(this@MainActivity)
        val bankOk = !a11yOn && !overlayOn
        card("Banking & UPI App Safety") {
            entry(
                if (bankOk) "Banking-safe profile active" else "Optional flags enabled",
                if (bankOk) "Accessibility & Overlay are OFF. No window reading, no backup, no QUERY_ALL_PACKAGES."
                else "Some banking/UPI apps warn if Accessibility or Overlay is ON. Tap below to turn them off when banking.",
                label(if (bankOk) "Safe" else "Review", 13f, if (bankOk) 0xFF7AD68B.toInt() else 0xFFFFB74D.toInt(), true)
            ) {}
            permission(
                "Accessibility (UI Interaction)",
                if (a11yOn) "ON — turn OFF if banking app blocks access" else "OFF (Safe) — optional for Click & Screen Off",
                a11yOn,
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            )
            permission(
                "Display over other apps",
                if (overlayOn) "ON — turn OFF if banking app warns" else "OFF (Safe) — optional for opening apps/links",
                overlayOn,
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, own)
            )
        }
        card("Permissions (only for what you use)") {
            permission("Notifications", "For 'Show a notification'",
                getSystemService(NotificationManager::class.java).areNotificationsEnabled(),
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
            permission("Modify system settings", "For brightness", Settings.System.canWrite(this@MainActivity),
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, own))
            permission("Do Not Disturb access", "For ringer modes",
                getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted,
                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            permission("No battery limit", "So macros keep running",
                getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName),
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, own))
        }
    }

    private fun LinearLayout.permission(title: String, why: String, given: Boolean, ask: Intent) =
        entry(title, why, label(if (given) "On" else "Allow", 14f, if (given) SECONDARY else CHOSEN, true)) {
            try { startActivity(ask) } catch (e: Exception) {
                AlertDialog.Builder(this@MainActivity).setMessage("Open this in your phone's Settings app.")
                    .setPositiveButton("OK", null).showGlass()
            }
        }

    override fun bottomBar(): View = LinearLayout(this).apply {
        background = glass(24, Glass.PANEL)
        setPadding(dp(6), dp(6), dp(6), dp(6))
        listOf("Macros" to R.drawable.ic_macros, "Log" to R.drawable.ic_log, "Settings" to R.drawable.ic_settings)
            .forEachIndexed { index, (name, res) ->
                val active = index == tab
                val color = if (active) CHOSEN else SECONDARY
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(6), dp(8), dp(6), dp(8))
                    if (active) background = glass(18, Glass.KEY, lit = false)
                    isClickable = true
                    isFocusable = true
                    addView(icon(res, color, 22))
                    addView(label(name, 11f, color, active).apply {
                        gravity = Gravity.CENTER
                        maxLines = 1
                    }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                        topMargin = dp(3)
                    })
                    setOnClickListener { tab = index; rebuild() }
                }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                    marginStart = dp(2)
                    marginEnd = dp(2)
                })
            }
    }
}

fun formatItemSubtitle(item: Item): String = when (item.type) {
    Trigger.TIME.name -> DayTimeSpec.display(item.value)
    Action.WAIT.name -> DurationSpec.display(item.value)
    Action.PIN_UNLOCK.name -> "•••• (redacted)"
    else -> {
        val value = item.label.ifEmpty { item.value }
        val unit = when {
            value.isEmpty() -> ""
            item.type.startsWith("BATTERY") || item.type == Action.MEDIA_VOLUME.name || item.type == Action.BRIGHTNESS.name -> "%"
            else -> ""
        }
        value + unit
    }
}

fun describe(item: Item, title: String?): String {
    val sub = formatItemSubtitle(item)
    return listOf(title ?: item.type, sub).filter { it.isNotEmpty() }.joinToString(" ")
}
