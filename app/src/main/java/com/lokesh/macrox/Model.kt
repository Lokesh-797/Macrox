package com.lokesh.macrox

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** What the person is asked for when a trigger, condition or action is added. */
enum class Input { NONE, TIME, TIME_RANGE, PERCENT, TEXT, APP, SECONDS }

enum class Trigger(val title: String, val input: Input = Input.NONE) {
    TIME("Every day at a time", Input.TIME),
    POWER_ON("Charger connected"),
    POWER_OFF("Charger disconnected"),
    BATTERY_BELOW("Battery drops to", Input.PERCENT),
    BATTERY_ABOVE("Battery reaches", Input.PERCENT),
    WIFI_ON("WiFi connected"),
    WIFI_OFF("WiFi disconnected"),
    SCREEN_ON("Screen on"),
    SCREEN_OFF("Screen off"),
    UNLOCK("Phone unlocked"),
    HEADPHONES_ON("Wired headphones plugged in"),
    HEADPHONES_OFF("Wired headphones removed"),
    BOOT("Phone started"),
}

enum class Condition(val title: String, val input: Input = Input.NONE) {
    CHARGING("Only while charging"),
    NOT_CHARGING("Only while not charging"),
    ON_WIFI("Only on WiFi"),
    BATTERY_BELOW("Only if battery is at or below", Input.PERCENT),
    BATTERY_ABOVE("Only if battery is at or above", Input.PERCENT),
    BETWEEN("Only between", Input.TIME_RANGE),
}

enum class Action(val title: String, val input: Input = Input.NONE) {
    NOTIFY("Show a notification", Input.TEXT),
    TOAST("Show a short message", Input.TEXT),
    SPEAK("Speak text", Input.TEXT),
    COPY("Copy text to clipboard", Input.TEXT),
    VIBRATE("Vibrate"),
    TORCH_ON("Torch on"),
    TORCH_OFF("Torch off"),
    MEDIA_VOLUME("Set media volume", Input.PERCENT),
    SOUND("Ringer: sound"),
    RING_VIBRATE("Ringer: vibrate"),
    SILENT("Ringer: silent"),
    BRIGHTNESS("Set brightness", Input.PERCENT),
    OPEN_APP("Open an app", Input.APP),
    OPEN_URL("Open a link", Input.TEXT),
    WAIT("Wait", Input.SECONDS),
}

/** One chosen trigger, condition or action. [label] is only for showing, e.g. an app's name. */
data class Item(val type: String, val value: String = "", val label: String = "") {
    fun json() = JSONObject().put("type", type).put("value", value).put("label", label)
    companion object {
        fun from(o: JSONObject) = Item(o.getString("type"), o.optString("value"), o.optString("label"))
    }
}

class Macro(
    var id: Long = System.currentTimeMillis(),
    var name: String = "",
    var enabled: Boolean = true,
    val triggers: MutableList<Item> = mutableListOf(),
    val conditions: MutableList<Item> = mutableListOf(),
    val actions: MutableList<Item> = mutableListOf(),
) {
    fun json(): JSONObject = JSONObject().put("id", id).put("name", name).put("enabled", enabled)
        .put("triggers", JSONArray(triggers.map { it.json() }))
        .put("conditions", JSONArray(conditions.map { it.json() }))
        .put("actions", JSONArray(actions.map { it.json() }))

    companion object {
        fun from(o: JSONObject) = Macro(o.getLong("id"), o.getString("name"), o.getBoolean("enabled"),
            items(o, "triggers"), items(o, "conditions"), items(o, "actions"))
        private fun items(o: JSONObject, key: String): MutableList<Item> {
            val a = o.optJSONArray(key) ?: return mutableListOf()
            return MutableList(a.length()) { Item.from(a.getJSONObject(it)) }
        }
    }
}

object Store {
    private fun prefs(c: Context) = c.getSharedPreferences("macrox", Context.MODE_PRIVATE)

    fun load(c: Context): List<Macro> {
        val a = JSONArray(prefs(c).getString("macros", "[]"))
        return List(a.length()) { Macro.from(a.getJSONObject(it)) }
    }

    private fun save(c: Context, macros: List<Macro>) =
        prefs(c).edit().putString("macros", JSONArray(macros.map { it.json() }).toString()).apply()

    fun put(c: Context, macro: Macro) {
        val all = load(c).toMutableList()
        val at = all.indexOfFirst { it.id == macro.id }
        if (at < 0) all.add(macro) else all[at] = macro
        save(c, all)
    }

    fun delete(c: Context, id: Long) = save(c, load(c).filter { it.id != id })

    fun running(c: Context) = prefs(c).getBoolean("running", true)
    fun setRunning(c: Context, on: Boolean) = prefs(c).edit().putBoolean("running", on).apply()

    fun log(c: Context): List<String> = prefs(c).getString("log", "")!!.split('\n').filter { it.isNotEmpty() }
    @Synchronized
    fun addLog(c: Context, line: String) {
        val time = java.text.SimpleDateFormat("dd MMM HH:mm:ss", java.util.Locale.US).format(java.util.Date())
        val all = listOf("$time  ${line.replace('\n', ' ')}") + log(c)
        prefs(c).edit().putString("log", all.take(100).joinToString("\n")).apply()
    }
    fun clearLog(c: Context) = prefs(c).edit().remove("log").apply()
}
