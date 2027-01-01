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
        card("Permissions (only for what you use)") {
            permission("Notifications", "For 'Show a notification'",
                getSystemService(NotificationManager::class.java).areNotificationsEnabled(),
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
            permission("Display over other apps", "For opening apps and links", Settings.canDrawOverlays(this@MainActivity),
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, own))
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
        setPadding(dp(4), dp(2), dp(4), dp(2))
        listOf("Macros" to R.drawable.ic_macros, "Log" to R.drawable.ic_log, "Settings" to R.drawable.ic_settings)
            .forEachIndexed { index, (name, res) ->
                val color = if (index == tab) CHOSEN else SECONDARY
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(0, dp(7), 0, dp(7))
                    addView(icon(res, color, 22))
                    addView(label(name, 11f, color, index == tab))
                    setOnClickListener { tab = index; rebuild() }
                }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            }
    }
}

fun describe(item: Item, title: String?): String {
    val value = item.label.ifEmpty { item.value }
    val unit = when {
        value.isEmpty() -> ""
        item.type.startsWith("BATTERY") || item.type == Action.MEDIA_VOLUME.name || item.type == Action.BRIGHTNESS.name -> "%"
        item.type == Action.WAIT.name -> " sec"
        else -> ""
    }
    return listOf(title ?: item.type, value + unit).filter { it.isNotEmpty() }.joinToString(" ")
}
