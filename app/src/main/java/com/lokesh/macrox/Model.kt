package com.lokesh.macrox

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** What the person is asked for when a trigger, condition or action is added. */
enum class Input { NONE, TIME, DAY_TIME, TIME_RANGE, PERCENT, TEXT, APP, DURATION, POINT, PIN, VAR }

enum class Trigger(val title: String, val category: String, val input: Input = Input.NONE) {
    TIME("Day/Time", "Date/Time", Input.DAY_TIME),
    POWER_ON("Charger connected", "Battery/Power"),
    POWER_OFF("Charger disconnected", "Battery/Power"),
    BATTERY_BELOW("Battery drops to", "Battery/Power", Input.PERCENT),
    BATTERY_ABOVE("Battery reaches", "Battery/Power", Input.PERCENT),
    WIFI_ON("WiFi connected", "Connectivity"),
    WIFI_OFF("WiFi disconnected", "Connectivity"),
    SCREEN_ON("Screen on", "Device Events"),
    SCREEN_OFF("Screen off", "Device Events"),
    UNLOCK("Phone unlocked", "Device Events"),
    HEADPHONES_ON("Wired headphones plugged in", "Device Events"),
    HEADPHONES_OFF("Wired headphones removed", "Device Events"),
    BOOT("Phone started", "Device Events"),
}

enum class Condition(val title: String, val category: String, val input: Input = Input.NONE) {
    SCREEN_ON("Screen On", "Device State"),
    SCREEN_OFF("Screen Off", "Device State"),
    CHARGING("Only while charging", "Battery/Power"),
    NOT_CHARGING("Only while not charging", "Battery/Power"),
    ON_WIFI("Only on WiFi", "Connectivity"),
    BATTERY_BELOW("Battery at or below", "Battery/Power", Input.PERCENT),
    BATTERY_ABOVE("Battery at or above", "Battery/Power", Input.PERCENT),
    BETWEEN("Between times", "Date/Time", Input.TIME_RANGE),
}

enum class Action(
    val title: String,
    val category: String,
    val input: Input = Input.NONE,
    val needsAccessibility: Boolean = false,
) {
    // Applications
    OPEN_APP("Open an app", "Applications", Input.APP),
    OPEN_URL("Open a link", "Applications", Input.TEXT),

    // Conditions/Loops
    WAIT("Wait", "Conditions/Loops", Input.DURATION),

    // Connectivity
    MOBILE_DATA_ON("Mobile Data On", "Connectivity"),
    MOBILE_DATA_OFF("Mobile Data Off", "Connectivity"),

    // Device Actions
    SCREEN_ON("Screen On", "Device Actions"),
    SCREEN_OFF("Screen Off", "Device Actions", needsAccessibility = true),
    PIN_UNLOCK("PIN Unlock", "Device Actions", Input.PIN, needsAccessibility = true),
    VIBRATE("Vibrate", "Device Actions"),
    TORCH_ON("Torch on", "Device Actions"),
    TORCH_OFF("Torch off", "Device Actions"),
    SPEAK("Speak text", "Device Actions", Input.TEXT),
    COPY("Copy text to clipboard", "Device Actions", Input.TEXT),

    // Device Settings
    MEDIA_VOLUME("Set media volume", "Device Settings", Input.PERCENT),
    SOUND("Ringer: sound", "Device Settings"),
    RING_VIBRATE("Ringer: vibrate", "Device Settings"),
    SILENT("Ringer: silent", "Device Settings"),
    BRIGHTNESS("Set brightness", "Device Settings", Input.PERCENT),

    // Logging
    LOG_MESSAGE("Write to log", "Logging", Input.TEXT),

    // Macrox Specific
    SET_VAR("Set local variable", "Macrox Specific", Input.VAR),

    // Notification
    NOTIFY("Show a notification", "Notification", Input.TEXT),
    TOAST("Show a short message", "Notification", Input.TEXT),

    // UI Interaction
    UI_CLICK("UI Interaction: Click", "UI Interaction", Input.POINT, needsAccessibility = true),
    UI_CLICK_TEXT("UI Interaction: Click (Retry)", "UI Interaction", Input.TEXT, needsAccessibility = true),
}

/** One local variable belonging to a macro. */
data class LocalVar(var name: String, var value: String = "") {
    fun json(): JSONObject = JSONObject().put("name", name).put("value", value)
    companion object {
        fun from(o: JSONObject) = LocalVar(o.getString("name"), o.optString("value"))
    }
}

/** One chosen trigger, condition or action. [label] is only for showing, e.g. an app's name. */
data class Item(
    val type: String,
    val value: String = "",
    val label: String = "",
    var enabled: Boolean = true,
    val constraints: MutableList<Item> = mutableListOf(),
) {
    fun json(): JSONObject = JSONObject()
        .put("type", type)
        .put("value", value)
        .put("label", label)
        .put("enabled", enabled)
        .apply {
            if (constraints.isNotEmpty()) {
                put("constraints", JSONArray(constraints.map { it.json() }))
            }
        }

    fun deepCopy(): Item = Item(
        type = type,
        value = value,
        label = label,
        enabled = enabled,
        constraints = constraints.map { it.deepCopy() }.toMutableList(),
    )

    companion object {
        fun from(o: JSONObject): Item {
            val cArr = o.optJSONArray("constraints")
            val cList = if (cArr != null) MutableList(cArr.length()) { from(cArr.getJSONObject(it)) } else mutableListOf()
            return Item(
                type = o.getString("type"),
                value = o.optString("value"),
                label = o.optString("label"),
                enabled = o.optBoolean("enabled", true),
                constraints = cList,
            )
        }
    }
}

class Macro(
    var id: Long = System.currentTimeMillis(),
    var name: String = "",
    var enabled: Boolean = true,
    val triggers: MutableList<Item> = mutableListOf(),
    val conditions: MutableList<Item> = mutableListOf(),
    val actions: MutableList<Item> = mutableListOf(),
    val variables: MutableList<LocalVar> = mutableListOf(),
    var category: String = Store.DEFAULT_CATEGORY,
    var createdAt: Long = System.currentTimeMillis(),
    var pinned: Boolean = false,
    var lastActivatedAt: Long = 0L,
) {
    fun cloneCopy(newId: Long = System.currentTimeMillis()): Macro = Macro(
        id = newId,
        name = if (name.isBlank()) "Macro (copy)" else "$name (copy)",
        enabled = enabled,
        triggers = triggers.map { it.deepCopy() }.toMutableList(),
        conditions = conditions.map { it.deepCopy() }.toMutableList(),
        actions = actions.map { it.deepCopy() }.toMutableList(),
        variables = variables.map { LocalVar(it.name, it.value) }.toMutableList(),
        category = category,
        createdAt = newId,
        pinned = false,
        lastActivatedAt = 0L,
    )

    fun json(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("enabled", enabled)
        .put("category", category)
        .put("createdAt", createdAt)
        .put("pinned", pinned)
        .put("lastActivatedAt", lastActivatedAt)
        .put("triggers", JSONArray(triggers.map { it.json() }))
        .put("conditions", JSONArray(conditions.map { it.json() }))
        .put("actions", JSONArray(actions.map { it.json() }))
        .put("variables", JSONArray(variables.map { it.json() }))

    companion object {
        fun from(o: JSONObject): Macro {
            val id = o.getLong("id")
            return Macro(
                id = id,
                name = o.getString("name"),
                enabled = o.optBoolean("enabled", true),
                triggers = items(o, "triggers"),
                conditions = items(o, "conditions"),
                actions = items(o, "actions"),
                variables = vars(o, "variables"),
                category = o.optString("category", Store.DEFAULT_CATEGORY).ifBlank { Store.DEFAULT_CATEGORY },
                createdAt = o.optLong("createdAt", id),
                pinned = o.optBoolean("pinned", false),
                lastActivatedAt = o.optLong("lastActivatedAt", 0L),
            )
        }
        private fun items(o: JSONObject, key: String): MutableList<Item> {
            val a = o.optJSONArray(key) ?: return mutableListOf()
            return MutableList(a.length()) { Item.from(a.getJSONObject(it)) }
        }
        private fun vars(o: JSONObject, key: String): MutableList<LocalVar> {
            val a = o.optJSONArray(key) ?: return mutableListOf()
            return MutableList(a.length()) { LocalVar.from(a.getJSONObject(it)) }
        }
    }
}

/** Formats relative last-activated time (sec / min / hour / Yesterday / N days ago). */
fun formatLastActivated(ts: Long): String {
    if (ts <= 0L) return "Last activated: Never"
    val diffSec = ((System.currentTimeMillis() - ts) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "Last activated: $diffSec sec ago"
        diffSec < 3600L -> {
            val m = diffSec / 60L
            "Last activated: $m min ago"
        }
        diffSec < 86400L -> {
            val h = diffSec / 3600L
            "Last activated: $h ${if (h == 1L) "hour" else "hours"} ago"
        }
        diffSec < 172800L -> "Last activated: Yesterday"
        else -> "Last activated: ${diffSec / 86400L} days ago"
    }
}

/** Parses and formats Day/Time trigger values. Supports legacy "HH:mm" and "HH:mm[:ss]|1,2,3,4,5,6,7". */
object DayTimeSpec {
    private val DAY_NAMES = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    // Calendar day of week mapping: Mon=2..Sat=7, Sun=1 -> index 1..7
    fun calendarToIndex(calDow: Int): Int = if (calDow == java.util.Calendar.SUNDAY) 7 else calDow - 1

    data class Parsed(val hour: Int, val minute: Int, val second: Int, val days: Set<Int>)

    fun parse(raw: String): Parsed {
        val parts = raw.split('|')
        val timeParts = parts[0].trim().split(':')
        val h = timeParts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 0
        val m = timeParts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val s = timeParts.getOrNull(2)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val days = if (parts.size > 1 && parts[1].isNotBlank()) {
            parts[1].split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..7 }.toSet()
        } else {
            (1..7).toSet()
        }
        return Parsed(h, m, s, if (days.isEmpty()) (1..7).toSet() else days)
    }

    fun format(hour: Int, minute: Int, second: Int = 0, days: Set<Int> = (1..7).toSet()): String {
        val t = if (second > 0) "%02d:%02d:%02d".format(java.util.Locale.US, hour, minute, second)
        else "%02d:%02d".format(java.util.Locale.US, hour, minute)
        return if (days.size == 7) t else "$t|${days.sorted().joinToString(",")}"
    }

    fun display(raw: String): String {
        val p = parse(raw)
        val t = if (p.second > 0) "%02d:%02d:%02d".format(java.util.Locale.US, p.hour, p.minute, p.second)
        else "%02d:%02d".format(java.util.Locale.US, p.hour, p.minute)
        val d = when {
            p.days.size == 7 -> "Mon - Sun"
            p.days == setOf(1, 2, 3, 4, 5) -> "Mon - Fri"
            p.days == setOf(6, 7) -> "Sat - Sun"
            else -> p.days.sorted().joinToString(", ") { DAY_NAMES[it - 1] }
        }
        return "$t  $d"
    }
}

/** Parses and formats Wait durations ("1", "10s", "20m", "1h"). */
object DurationSpec {
    fun toMillis(raw: String): Long {
        val s = raw.trim().lowercase()
        return when {
            s.endsWith("h") -> (s.dropLast(1).toLongOrNull() ?: 0L) * 3_600_000L
            s.endsWith("m") -> (s.dropLast(1).toLongOrNull() ?: 0L) * 60_000L
            s.endsWith("s") -> (s.dropLast(1).toLongOrNull() ?: 0L) * 1_000L
            else -> (s.toLongOrNull() ?: 0L) * 1_000L
        }.coerceAtLeast(0L)
    }

    fun display(raw: String): String {
        val s = raw.trim().lowercase()
        return when {
            s.endsWith("h") -> {
                val n = s.dropLast(1).toLongOrNull() ?: 0L
                "$n hour" + if (n == 1L) "" else "s"
            }
            s.endsWith("m") -> {
                val n = s.dropLast(1).toLongOrNull() ?: 0L
                "$n minute" + if (n == 1L) "" else "s"
            }
            s.endsWith("s") -> {
                val n = s.dropLast(1).toLongOrNull() ?: 0L
                "$n second" + if (n == 1L) "" else "s"
            }
            else -> {
                val n = s.toLongOrNull() ?: 0L
                "$n second" + if (n == 1L) "" else "s"
            }
        }
    }
}

object Store {
    const val DEFAULT_CATEGORY = "Uncategorised"
    const val MACROX_FORMAT = "macrox-archive"
    const val MACROX_VERSION = 1
    const val MACROX_EXT = ".macrox"
    const val MACROX_MIME = "application/x-macrox"

    val BUILTIN_CATEGORIES = listOf(
        "Uncategorised",
        "Config",
        "Entertainment",
        "Gaming",
        "Music & Audio",
        "Security",
        "Utilities",
    )

    private fun prefs(c: Context) = c.getSharedPreferences("macrox", Context.MODE_PRIVATE)

    // Persistent cross-macro clipboard for trigger/action/constraint Copy & Paste
    fun copyItem(c: Context, kind: String, item: Item) {
        prefs(c).edit()
            .putString("clip_kind", kind)
            .putString("clip_item", item.deepCopy().json().toString())
            .apply()
    }

    fun copiedKind(c: Context): String? = prefs(c).getString("clip_kind", null)

    fun copiedItem(c: Context): Item? {
        val raw = prefs(c).getString("clip_item", null) ?: return null
        return try { Item.from(JSONObject(raw)) } catch (_: Exception) { null }
    }

    fun hasCopied(c: Context, kind: String): Boolean =
        copiedKind(c) == kind && copiedItem(c) != null

    fun clearCopied(c: Context) {
        prefs(c).edit().remove("clip_kind").remove("clip_item").apply()
    }

    fun load(c: Context): List<Macro> {
        val a = JSONArray(prefs(c).getString("macros", "[]"))
        return List(a.length()) { Macro.from(a.getJSONObject(it)) }
    }

    fun saveAll(c: Context, macros: List<Macro>) =
        prefs(c).edit().putString("macros", JSONArray(macros.map { it.json() }).toString()).apply()

    fun put(c: Context, macro: Macro) {
        val all = load(c).toMutableList()
        val at = all.indexOfFirst { it.id == macro.id }
        if (at < 0) all.add(macro) else all[at] = macro
        saveAll(c, all)
    }

    @Synchronized
    fun recordActivated(c: Context, macroId: Long) {
        val all = load(c)
        val target = all.firstOrNull { it.id == macroId } ?: return
        target.lastActivatedAt = System.currentTimeMillis()
        saveAll(c, all)
    }

    fun delete(c: Context, id: Long) = saveAll(c, load(c).filter { it.id != id })

    fun categories(c: Context): List<String> {
        val saved = prefs(c).getStringSet("custom_categories", emptySet()) ?: emptySet()
        return (BUILTIN_CATEGORIES + saved.filter { it.isNotBlank() }.sortedBy { it.lowercase() }).distinct()
    }

    fun addCategory(c: Context, raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        val existing = categories(c).firstOrNull { it.equals(clean, ignoreCase = true) }
        if (existing != null) return existing
        val saved = (prefs(c).getStringSet("custom_categories", emptySet()) ?: emptySet()).toMutableSet()
        saved.add(clean)
        prefs(c).edit().putStringSet("custom_categories", saved).apply()
        return clean
    }

    fun sortMode(c: Context): String = prefs(c).getString("sort_mode", "date") ?: "date"
    fun setSortMode(c: Context, mode: String) = prefs(c).edit().putString("sort_mode", mode).apply()

    /** Exports one or multiple macros into a single .macrox archive payload. */
    fun exportMacrosArchive(macros: List<Macro>): String = JSONObject()
        .put("format", MACROX_FORMAT)
        .put("version", MACROX_VERSION)
        .put("exportedAt", System.currentTimeMillis())
        .put("macros", JSONArray(macros.map { it.json() }))
        .toString(2)

    /** Strictly parses a .macrox archive. Throws IllegalArgumentException if not a valid Macrox file. */
    fun parseMacrosArchive(raw: String): List<Macro> {
        val trimmed = raw.trim()
        require(trimmed.startsWith("{")) { "Not a valid .macrox file" }
        val obj = JSONObject(trimmed)
        require(obj.optString("format") == MACROX_FORMAT) {
            "Only Macrox (.macrox) files can be imported"
        }
        val arr = obj.optJSONArray("macros") ?: throw IllegalArgumentException("No macros inside .macrox file")
        val list = mutableListOf<Macro>()
        for (i in 0 until arr.length()) {
            list.add(Macro.from(arr.getJSONObject(i)))
        }
        return list
    }

    fun collapsedCategories(c: Context): Set<String> =
        prefs(c).getStringSet("collapsed_cats", emptySet()) ?: emptySet()

    fun toggleCategoryCollapsed(c: Context, name: String) {
        val set = collapsedCategories(c).toMutableSet()
        if (!set.add(name)) set.remove(name)
        prefs(c).edit().putStringSet("collapsed_cats", set).apply()
    }

    /**
     * Imports only selected macros from a parsed .macrox archive.
     * Skips any macro already saved (same ID or same name + triggers/actions signature).
     * Returns Pair(importedCount, skippedCount).
     */
    fun importSelectedMacros(c: Context, chosen: List<Macro>): Pair<Int, Int> {
        if (chosen.isEmpty()) return 0 to 0
        val existing = load(c).toMutableList()
        val usedIds = existing.map { it.id }.toMutableSet()
        fun signature(m: Macro) =
            "${m.name.trim().lowercase()}|${JSONArray(m.triggers.map { it.json() })}|${JSONArray(m.actions.map { it.json() })}"
        val existingSigs = existing.map { signature(it) }.toMutableSet()
        var imported = 0
        var skipped = 0
        var stamp = System.currentTimeMillis()
        chosen.forEach { m ->
            val sig = signature(m)
            if (m.id in usedIds || sig in existingSigs) {
                skipped++
                return@forEach
            }
            if (m.category.isNotBlank()) addCategory(c, m.category)
            while (m.id in usedIds) { m.id = stamp++; m.createdAt = m.id }
            usedIds.add(m.id)
            existingSigs.add(sig)
            existing.add(m)
            imported++
        }
        saveAll(c, existing)
        return imported to skipped
    }

    fun running(c: Context) = prefs(c).getBoolean("running", true)
    fun setRunning(c: Context, on: Boolean) = prefs(c).edit().putBoolean("running", on).apply()

    /** When enabled, Macrox avoids starting/requiring risky permissions and warns in Settings. */
    fun bankingSafeMode(c: Context) = prefs(c).getBoolean("banking_safe_mode", true)
    fun setBankingSafeMode(c: Context, on: Boolean) = prefs(c).edit().putBoolean("banking_safe_mode", on).apply()

    /** Screen Content trigger poll/throttle rate in milliseconds (default 1000ms = 1s). */
    fun readScreenUpdateRateMs(c: Context): Long = prefs(c).getLong("screen_update_rate_ms", 1000L)
    fun setReadScreenUpdateRateMs(c: Context, ms: Long) = prefs(c).edit().putLong("screen_update_rate_ms", ms).apply()

    fun log(c: Context): List<String> = prefs(c).getString("log", "")!!.split('\n').filter { it.isNotEmpty() }
    @Synchronized
    fun addLog(c: Context, line: String) {
        val time = java.text.SimpleDateFormat("dd MMM HH:mm:ss", java.util.Locale.US).format(java.util.Date())
        val all = listOf("$time  ${line.replace('\n', ' ')}") + log(c)
        prefs(c).edit().putString("log", all.take(100).joinToString("\n")).apply()
    }
    fun clearLog(c: Context) = prefs(c).edit().remove("log").apply()
}
