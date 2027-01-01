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
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.widget.Toast
import java.util.Calendar

/** Checks conditions and carries out actions. */
object Engine {
    private val main = Handler(Looper.getMainLooper())

    fun fire(context: Context, type: Trigger, matches: (Item) -> Boolean = { true }) {
        val c = context.applicationContext
        if (!Store.running(c)) return
        Store.load(c).filter { m -> m.enabled && m.triggers.any { it.type == type.name && matches(it) } }
            .forEach { run(c, it) }
    }

    fun run(c: Context, macro: Macro, checkConditions: Boolean = true) {
        if (checkConditions && !macro.conditions.all { holds(c, it) }) {
            Store.addLog(c, "${macro.name}: skipped, condition not met")
            return
        }
        Store.addLog(c, "${macro.name}: ran")
        step(c, macro, 0)
    }

    private fun step(c: Context, macro: Macro, index: Int) {
        val item = macro.actions.getOrNull(index) ?: return
        var delay = 0L
        try {
            if (item.type == Action.WAIT.name) delay = (item.value.toLongOrNull() ?: 0) * 1000
            else perform(c, item)
        } catch (e: Exception) {
            val what = Action.values().firstOrNull { it.name == item.type }?.title ?: item.type
            Store.addLog(c, "${macro.name}: '$what' failed, check Settings > Permissions (${e.javaClass.simpleName})")
        }
        main.postDelayed({ step(c, macro, index + 1) }, delay)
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

    private fun minutes(text: String) = text.split(':').let { it[0].toInt() * 60 + it[1].toInt() }

    private fun holds(c: Context, item: Item): Boolean = when (Condition.valueOf(item.type)) {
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

    private fun perform(c: Context, item: Item) {
        val audio = c.getSystemService(AudioManager::class.java)
        when (Action.valueOf(item.type)) {
            Action.NOTIFY -> {
                val nm = c.getSystemService(NotificationManager::class.java)
                check(nm.areNotificationsEnabled())
                nm.createNotificationChannel(NotificationChannel("actions", "Macro messages", NotificationManager.IMPORTANCE_HIGH))
                nm.notify(item.value.hashCode(), Notification.Builder(c, "actions")
                    .setSmallIcon(R.drawable.ic_macros).setContentTitle("Macrox").setContentText(item.value)
                    .setAutoCancel(true).build())
            }
            Action.TOAST -> Toast.makeText(c, item.value, Toast.LENGTH_LONG).show()
            Action.SPEAK -> speak(c, item.value)
            Action.COPY -> c.getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("Macrox", item.value))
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
                check(Settings.System.canWrite(c))
                Settings.System.putInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                Settings.System.putInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS,
                    (item.value.toInt() * 255 / 100).coerceAtLeast(1))
            }
            Action.OPEN_APP -> open(c, c.packageManager.getLaunchIntentForPackage(item.value)!!)
            Action.OPEN_URL -> open(c, Intent(Intent.ACTION_VIEW, Uri.parse(
                if ("://" in item.value) item.value else "https://${item.value}")))
            Action.WAIT -> Unit // handled by step()
        }
    }

    private fun open(c: Context, intent: Intent) {
        // Android only lets a background app open screens with "Display over other apps"
        check(Settings.canDrawOverlays(c))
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
