package com.lokesh.macrox

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.BatteryManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import java.util.Calendar

/** Stays alive so that Android delivers battery, screen, headphone and WiFi changes. */
class MacroService : Service() {
    private var lastBattery = -1
    private var lastTempC = Int.MIN_VALUE
    private val wifiNetworks = mutableSetOf<Network>()
    private var wifiSettled = false
    private val main = Handler(Looper.getMainLooper())

    private fun matchesMetric(raw: String, before: Int, current: Int): Boolean {
        val obj = try { org.json.JSONObject(raw) } catch (_: Exception) { return false }
        return when (obj.optString("mode", "any")) {
            "any" -> true
            "dec" -> {
                val target = obj.optInt("value", 50)
                current <= target && before > target
            }
            "inc" -> {
                val target = obj.optInt("value", 50)
                current >= target && before < target
            }
            else -> false
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_POWER_CONNECTED -> Engine.fire(c, Trigger.POWER_ON)
                Intent.ACTION_POWER_DISCONNECTED -> Engine.fire(c, Trigger.POWER_OFF)
                Intent.ACTION_SCREEN_ON -> Engine.fire(c, Trigger.SCREEN_ON)
                Intent.ACTION_SCREEN_OFF -> Engine.fire(c, Trigger.SCREEN_OFF)
                Intent.ACTION_USER_PRESENT -> Engine.fire(c, Trigger.UNLOCK)
                Intent.ACTION_HEADSET_PLUG -> if (!isInitialStickyBroadcast) Engine.fire(c,
                    if (i.getIntExtra("state", 0) == 1) Trigger.HEADPHONES_ON else Trigger.HEADPHONES_OFF)
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) * 100 /
                        i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    val before = lastBattery
                    lastBattery = level
                    if (before >= 0 && before != level) {
                        // Legacy triggers
                        Engine.fire(c, Trigger.BATTERY_BELOW) { level <= it.value.toInt() && before > it.value.toInt() }
                        Engine.fire(c, Trigger.BATTERY_ABOVE) { level >= it.value.toInt() && before < it.value.toInt() }
                        // New Battery Level trigger
                        Engine.fireByType(c, "TRG_BATTERY_LEVEL") { matchesMetric(it.value, before, level) }
                    }
                    val tempC = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10
                    val prevTemp = lastTempC
                    lastTempC = tempC
                    if (prevTemp != Int.MIN_VALUE && prevTemp != tempC) {
                        Engine.fireByType(c, "TRG_BATTERY_TEMP") { matchesMetric(it.value, prevTemp, tempC) }
                    }
                }
            }
        }
    }

    private val wifi = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            main.post {
                if (wifiNetworks.add(network) && wifiNetworks.size == 1 && wifiSettled) Engine.fire(this@MacroService, Trigger.WIFI_ON)
            }
        }
        override fun onLost(network: Network) {
            main.post {
                if (wifiNetworks.remove(network) && wifiNetworks.isEmpty()) Engine.fire(this@MacroService, Trigger.WIFI_OFF)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("service", "Running in background", NotificationManager.IMPORTANCE_MIN))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        startForeground(1, Notification.Builder(this, "service").setSmallIcon(R.drawable.ic_macros)
            .setContentTitle("Macrox is running").setContentIntent(open).build())
        registerReceiver(receiver, IntentFilter().apply {
            listOf(Intent.ACTION_POWER_CONNECTED, Intent.ACTION_POWER_DISCONNECTED, Intent.ACTION_SCREEN_ON,
                Intent.ACTION_SCREEN_OFF, Intent.ACTION_USER_PRESENT, Intent.ACTION_HEADSET_PLUG,
                Intent.ACTION_BATTERY_CHANGED).forEach { addAction(it) }
        })
        val cm = getSystemService(ConnectivityManager::class.java)
        cm.registerNetworkCallback(NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), wifi)
        // networks that are already there when we start are not a "WiFi connected" event
        main.postDelayed({ wifiSettled = true }, 3000)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.getBooleanExtra(EXTRA_BOOT, false) == true) Engine.fire(this, Trigger.BOOT)
        schedule(this)
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterReceiver(receiver)
        getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(wifi)
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_BOOT = "boot"

        /** Starts or stops the service to match the master switch, and sets the time alarms. */
        fun sync(c: Context, boot: Boolean = false) {
            val intent = Intent(c, MacroService::class.java).putExtra(EXTRA_BOOT, boot)
            if (Store.running(c)) c.startForegroundService(intent) else c.stopService(intent)
            schedule(c)
        }

        private fun alarm(c: Context, time: String) = PendingIntent.getBroadcast(c, 0,
            Intent(c, SystemReceiver::class.java).setAction(SystemReceiver.ALARM).setData(Uri.parse("macrox:$time")),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        /** One exact alarm for every active Day/Time spec; alarms no longer wanted are cancelled. */
        fun schedule(c: Context) {
            val manager = c.getSystemService(AlarmManager::class.java)
            val prefs = c.getSharedPreferences("macrox_alarms", Context.MODE_PRIVATE)
            prefs.getStringSet("times", emptySet())!!.forEach { manager.cancel(alarm(c, it)) }
            val times = if (!Store.running(c)) emptySet() else Store.load(c).filter { it.enabled }
                .flatMap { it.triggers }
                .filter { it.enabled && it.type == Trigger.TIME.name }
                .map { it.value }.toSet()
            prefs.edit().putStringSet("times", times).apply()
            val now = System.currentTimeMillis()
            times.forEach { raw ->
                val p = DayTimeSpec.parse(raw)
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, p.hour)
                    set(Calendar.MINUTE, p.minute)
                    set(Calendar.SECOND, p.second)
                    set(Calendar.MILLISECOND, 0)
                }
                var found = false
                for (offset in 0..7) {
                    if (cal.timeInMillis > now) {
                        val dayIdx = DayTimeSpec.calendarToIndex(cal.get(Calendar.DAY_OF_WEEK))
                        if (dayIdx in p.days) {
                            found = true
                            break
                        }
                    }
                    cal.add(Calendar.DAY_OF_MONTH, 1)
                }
                if (!found) return@forEach
                val at = cal.timeInMillis
                if (android.os.Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms())
                    manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm(c, raw))
                else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm(c, raw))
            }
        }
    }
}

/** Phone start, app update, clock changes and the time alarms. */
class SystemReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == ALARM) {
            val raw = i.data?.schemeSpecificPart ?: return
            Engine.fire(c, Trigger.TIME) { it.value == raw }
            MacroService.schedule(c)
        } else MacroService.sync(c, boot = i.action == Intent.ACTION_BOOT_COMPLETED)
    }

    companion object { const val ALARM = "com.lokesh.macrox.ALARM" }
}
