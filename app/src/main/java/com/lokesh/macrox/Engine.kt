package com.lokesh.macrox

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.widget.Toast
import java.util.Calendar

/** Checks conditions and carries out actions. */
object Engine {
    private val main = Handler(Looper.getMainLooper())

    fun fire(context: Context, type: Trigger, matches: (Item) -> Boolean = { true }) =
        fireByType(context, type.name, matches)

    fun fireByType(context: Context, typeName: String, matches: (Item) -> Boolean = { true }) {
        val c = context.applicationContext
        if (!Store.running(c)) return
        Store.load(c).filter { m ->
            m.enabled && m.triggers.any { t ->
                t.enabled && t.type == typeName && matches(t) && t.constraints.all { holds(c, it) }
            }
        }.forEach { run(c, it) }
    }

    fun holdsCheck(c: Context, item: Item): Boolean = holds(c, item)

    fun run(c: Context, macro: Macro, checkConditions: Boolean = true) {
        if (checkConditions && !macro.conditions.filter { it.enabled }.all { holds(c, it) }) {
            Store.addLog(c, "${macro.name}: skipped, constraint not met")
            return
        }
        Store.recordActivated(c, macro.id)
        Store.addLog(c, "${macro.name}: ran")
        step(c, macro, 0)
    }

    private fun step(c: Context, macro: Macro, index: Int) {
        val item = macro.actions.getOrNull(index) ?: return
        if (!item.enabled) {
            step(c, macro, index + 1)
            return
        }
        var delay = 0L
        try {
            if (item.type == Action.WAIT.name) delay = DurationSpec.toMillis(item.value)
            else perform(c, macro, item)
        } catch (e: Exception) {
            val what = Action.values().firstOrNull { it.name == item.type }?.title ?: item.type
            val msg = if (e.message.isNullOrBlank()) e.javaClass.simpleName else e.message
            Store.addLog(c, "${macro.name}: '$what' failed ($msg)")
        }
        main.postDelayed({ step(c, macro, index + 1) }, delay)
    }

    private fun resolveVars(macro: Macro, text: String): String =
        resolveMagicText(null, macro, text)

    /** Resolves Macrox dynamic variables (Images 1–2) plus macro local variables. */
    fun resolveMagicText(c: Context?, macro: Macro?, text: String): String {
        var out = text
        macro?.variables?.forEach { v -> out = out.replace("{${v.name}}", v.value) }
        if (c == null || !out.contains('{')) return out
        val cal = Calendar.getInstance()
        val pkg = MacroAccessibilityService.lastForegroundPkg
        val appName = try {
            if (pkg.isNotEmpty()) c.packageManager.getApplicationLabel(c.packageManager.getApplicationInfo(pkg, 0)).toString()
            else ""
        } catch (_: Exception) { "" }
        val clip = try {
            c.getSystemService(ClipboardManager::class.java)?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        } catch (_: Exception) { "" }
        val battIntent = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val battTemp = (battIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10
        val battVolt = (battIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0) / 1000.0
        val bm = c.getSystemService(BatteryManager::class.java)
        val battCurr = (bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0) / 1000
        val bright = try { android.provider.Settings.System.getInt(c.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS) } catch (_: Exception) { -1 }
        val timeout = try { android.provider.Settings.System.getInt(c.contentResolver, android.provider.Settings.System.SCREEN_OFF_TIMEOUT) / 1000 } catch (_: Exception) { -1 }
        val map = mapOf(
            "{app_name}" to appName,
            "{app_package}" to pkg,
            "{foreground_app_name}" to appName,
            "{foreground_app_package}" to pkg,
            "{brightness}" to bright.toString(),
            "{brightness_alt}" to bright.toString(),
            "{screen_timeout}" to timeout.toString(),
            "{battery}" to battery(c).toString(),
            "{battery_temp}" to battTemp.toString(),
            "{battery_current}" to battCurr.toString(),
            "{battery_voltage}" to "%.2f".format(java.util.Locale.US, battVolt),
            "{power_state}" to if (charging(c)) "On" else "Off",
            "{clipboard}" to clip,
            "{day_of_month}" to "%02d".format(cal.get(Calendar.DAY_OF_MONTH)),
            "{month_name}" to java.text.SimpleDateFormat("MMMM", java.util.Locale.US).format(cal.time),
            "{month}" to "%02d".format(cal.get(Calendar.MONTH) + 1),
            "{year}" to cal.get(Calendar.YEAR).toString(),
            "{hour}" to "%02d".format(cal.get(Calendar.HOUR_OF_DAY)),
            "{hour_12}" to "%02d".format(if (cal.get(Calendar.HOUR) == 0) 12 else cal.get(Calendar.HOUR)),
            "{minute}" to "%02d".format(cal.get(Calendar.MINUTE)),
            "{second}" to "%02d".format(cal.get(Calendar.SECOND)),
            "{am_pm}" to if (cal.get(Calendar.AM_PM) == Calendar.AM) "AM" else "PM",
            "{system_time}" to java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(cal.time),
        )
        map.forEach { (k, v) -> if (out.contains(k)) out = out.replace(k, v) }
        return out
    }

    fun battery(c: Context): Int {
        val i = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return -1
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        return i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) * 100 / scale
    }

    private fun charging(c: Context) =
        (c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0

    private fun onWifi(c: Context): Boolean {
        val cm = c.getSystemService(ConnectivityManager::class.java)
        return cm.allNetworks.any { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }
    }

    private fun screenOn(c: Context): Boolean =
        c.getSystemService(PowerManager::class.java).isInteractive

    private fun minutes(text: String) = text.split(':').let { it[0].toInt() * 60 + it[1].toInt() }

    private fun holds(c: Context, item: Item): Boolean {
        if (!item.enabled) return true
        val cond = Condition.values().firstOrNull { it.name == item.type } ?: return true
        return when (cond) {
            Condition.SCREEN_ON -> screenOn(c)
            Condition.SCREEN_OFF -> !screenOn(c)
            Condition.CHARGING -> charging(c)
            Condition.NOT_CHARGING -> !charging(c)
            Condition.ON_WIFI -> onWifi(c)
            Condition.BATTERY_BELOW -> battery(c) <= item.value.toInt()
            Condition.BATTERY_ABOVE -> battery(c) >= item.value.toInt()
            Condition.BETWEEN -> {
                val (from, to) = item.value.split('-').map { minutes(it) }
                val now = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) }
                if (from <= to) now in from..to else now >= from || now <= to // over midnight
            }
        }
    }

    private fun postNotification(c: Context, title: String, text: String, id: Int) {
        val nm = c.getSystemService(NotificationManager::class.java)
        check(nm.areNotificationsEnabled()) { "Enable Notifications in Settings" }
        val channel = NotificationChannel("macrox_alerts", "Macro alerts", NotificationManager.IMPORTANCE_HIGH).apply {
            enableVibration(true)
            setShowBadge(true)
        }
        nm.createNotificationChannel(channel)
        nm.notify(
            id,
            Notification.Builder(c, "macrox_alerts")
                .setSmallIcon(R.drawable.ic_macros)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .build()
        )
    }

    private fun perform(c: Context, macro: Macro, item: Item) {
        val audio = c.getSystemService(AudioManager::class.java)
        val act = Action.values().firstOrNull { it.name == item.type }
        if (act == null) {
            when (item.type) {
                "ACT_DISPLAY_DIALOG" -> {
                    val raw = resolveVars(macro, item.value)
                    val parts = raw.split("||", limit = 2)
                    val dlgTitle = if (parts.size == 2) parts[0].ifBlank { macro.name } else macro.name
                    val dlgMsg = if (parts.size == 2) parts[1] else raw
                    try {
                        val i = Intent(c, DialogActivity::class.java)
                            .putExtra("title", dlgTitle)
                            .putExtra("message", dlgMsg)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                        c.startActivity(i)
                    } catch (_: Exception) {
                        postNotification(c, dlgTitle, dlgMsg, item.hashCode())
                    }
                }
                "ACT_BUBBLE_NOTIF" -> {
                    val text = resolveVars(macro, item.value).ifBlank { macro.name }
                    postNotification(c, macro.name.ifBlank { "Macrox" }, text, ("bubble_" + text).hashCode())
                }
                "ACT_CLEAR_NOTIFS" -> c.getSystemService(NotificationManager::class.java).cancelAll()
                "ACT_HOME" -> c.startActivity(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                "ACT_SHARE_TEXT" -> {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, resolveVars(macro, item.value))
                    }
                    c.startActivity(Intent.createChooser(share, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                "ACT_CLEAR_LOG" -> Store.clearLog(c)
                "ACT_OPEN_LOG" -> c.startActivity(Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                else -> {
                    val title = Catalog.actionTitle(item.type)
                    Store.addLog(c, "${macro.name}: '$title' logged (system API pending)")
                }
            }
            return
        }
        when (act) {
            Action.NOTIFY -> {
                val text = resolveVars(macro, item.value).ifBlank { macro.name }
                postNotification(c, "Macrox", text, text.hashCode())
            }
            Action.TOAST -> Toast.makeText(c, resolveVars(macro, item.value), Toast.LENGTH_LONG).show()
            Action.SPEAK -> speak(c, resolveVars(macro, item.value))
            Action.COPY -> c.getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("Macrox", resolveVars(macro, item.value)))
            Action.VIBRATE -> @Suppress("DEPRECATION") c.getSystemService(Vibrator::class.java)
                .vibrate(VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE))
            Action.TORCH_ON -> torch(c, true)
            Action.TORCH_OFF -> torch(c, false)
            Action.MEDIA_VOLUME -> audio.setStreamVolume(AudioManager.STREAM_MUSIC,
                audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) * item.value.toInt() / 100, 0)
            Action.SOUND -> audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
            Action.RING_VIBRATE -> audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
            Action.SILENT -> audio.ringerMode = AudioManager.RINGER_MODE_SILENT
            Action.BRIGHTNESS -> {
                check(Settings.System.canWrite(c)) { "Allow Modify system settings" }
                Settings.System.putInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                Settings.System.putInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS,
                    (item.value.toInt() * 255 / 100).coerceAtLeast(1))
            }
            Action.OPEN_APP -> open(c, c.packageManager.getLaunchIntentForPackage(item.value)!!)
            Action.OPEN_URL -> {
                val url = resolveVars(macro, item.value)
                open(c, Intent(Intent.ACTION_VIEW, Uri.parse(
                    if ("://" in url) url else "https://$url")))
            }
            Action.SCREEN_ON -> wakeScreen(c)
            Action.SCREEN_OFF -> {
                check(MacroAccessibilityService.isEnabled(c)) { "Enable optional Macrox Accessibility option" }
                check(MacroAccessibilityService.lockScreen()) { "Screen Off requires Android 9+ and Accessibility" }
            }
            Action.MOBILE_DATA_ON, Action.MOBILE_DATA_OFF -> {
                val label = if (item.type == Action.MOBILE_DATA_ON.name) "On" else "Off"
                if (Build.VERSION.SDK_INT >= 29 && Settings.canDrawOverlays(c)) {
                    c.startActivity(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    Store.addLog(c, "${macro.name}: opened Internet panel (Android restricts silent Mobile Data $label)")
                } else {
                    Store.addLog(c, "${macro.name}: Android restricts silent Mobile Data $label without root/Shizuku")
                }
            }
            Action.PIN_UNLOCK -> {
                // Never log the PIN value itself
                check(MacroAccessibilityService.isEnabled(c)) { "Enable optional Macrox Accessibility option" }
                Store.addLog(c, "${macro.name}: PIN Unlock configured (**** — automatic lockscreen bypass is restricted on Android)")
            }
            Action.UI_CLICK -> {
                check(MacroAccessibilityService.isEnabled(c)) { "Enable optional Macrox UI Interaction Accessibility" }
                val coords = item.value.split(',').mapNotNull { it.trim().toFloatOrNull() }
                check(coords.size == 2) { "Invalid coordinates (use x,y)" }
                check(MacroAccessibilityService.click(coords[0], coords[1])) { "Gesture dispatch failed" }
            }
            Action.UI_CLICK_TEXT -> {
                check(MacroAccessibilityService.isEnabled(c)) { "Enable optional Macrox UI Interaction Accessibility" }
                Store.addLog(c, "${macro.name}: UI text lookup is disabled in banking-safe accessibility profile; use coordinate click (x,y)")
            }
            Action.SET_VAR -> {
                val eq = item.value.indexOf('=')
                if (eq > 0) {
                    val k = item.value.substring(0, eq).trim()
                    val v = resolveVars(macro, item.value.substring(eq + 1))
                    val existing = macro.variables.firstOrNull { it.name == k }
                    if (existing != null) existing.value = v else macro.variables.add(LocalVar(k, v))
                    Store.put(c, macro)
                }
            }
            Action.LOG_MESSAGE -> Store.addLog(c, "${macro.name}: ${resolveVars(macro, item.value)}")
            Action.WAIT -> Unit // handled by step()
        }
    }

    @Suppress("DEPRECATION")
    private fun wakeScreen(c: Context) {
        val pm = c.getSystemService(PowerManager::class.java)
        val wl = pm.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP or PowerManager.ON_AFTER_RELEASE,
            "macrox:screen_on"
        )
        wl.acquire(3000L)
        if (wl.isHeld) wl.release()
    }

    private fun open(c: Context, intent: Intent) {
        // Android only lets a background app open screens with "Display over other apps"
        check(Settings.canDrawOverlays(c)) { "Allow Display over other apps" }
        c.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun torch(c: Context, on: Boolean) {
        val cameras = c.getSystemService(CameraManager::class.java)
        val id = cameras.cameraIdList.first {
            cameras.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
        cameras.setTorchMode(id, on)
    }

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private fun speak(c: Context, text: String) {
        if (ttsReady) {
            tts?.speak(text, TextToSpeech.QUEUE_ADD, null, "macrox")
            return
        }
        tts = TextToSpeech(c) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) tts?.speak(text, TextToSpeech.QUEUE_ADD, null, "macrox")
        }
    }
}
