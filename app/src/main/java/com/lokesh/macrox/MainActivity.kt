package com.lokesh.macrox

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.InputMethodManager
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast

class MainActivity : Screen() {
    private var tab = 0
    private var searchOpen = false
    private var searchQuery = ""
    private var pendingExportData: String? = null
    private var focusSearchOnBuild = false
    private var permissionsExpanded = false

    private val REQ_IMPORT_FILE = 101
    private val REQ_EXPORT_FILE = 102

    override fun onKeyboardHidden() {
        if (tab == 0 && searchOpen) {
            searchOpen = false
            searchQuery = ""
            rebuild()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tab = savedInstanceState?.getInt("tab") ?: 0
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        handleIncomingMacroxIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingMacroxIntent(intent)
    }

    private fun handleIncomingMacroxIntent(i: Intent?) {
        if (i?.action != Intent.ACTION_VIEW) return
        val uri = i.data ?: return
        i.data = null
        importFromUri(uri)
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

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != Activity.RESULT_OK || data?.data == null) return
        val uri = data.data ?: return
        when (requestCode) {
            REQ_IMPORT_FILE -> importFromUri(uri)
            REQ_EXPORT_FILE -> {
                val payload = pendingExportData ?: return
                try {
                    contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                    toast("Exported .macrox file")
                } catch (e: Exception) {
                    toast("Export failed: ${e.message ?: "error"}")
                } finally {
                    pendingExportData = null
                }
            }
        }
    }

    private fun importFromUri(uri: Uri) {
        try {
            val raw = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
            handleImportPayload(raw)
        } catch (e: Exception) {
            toast("Import failed: ${e.message ?: "invalid .macrox file"}")
        }
    }

    private fun handleImportPayload(raw: String) {
        val parsed = try {
            Store.parseMacrosArchive(raw)
        } catch (e: Exception) {
            toast(e.message ?: "Only Macrox (.macrox) files can be imported")
            return
        }
        if (parsed.isEmpty()) {
            toast("No macros found in .macrox file")
            return
        }
        showSelectMacrosDialog("Import Macros (${parsed.size})", parsed, "Import") { chosen ->
            val (imported, skipped) = Store.importSelectedMacros(this, chosen)
            MacroService.schedule(this)
            val msg = when {
                imported > 0 && skipped > 0 -> "Imported $imported macro(s), skipped $skipped duplicate(s)"
                imported > 0 -> "Imported $imported macro(s)"
                skipped > 0 -> "Already saved — skipped $skipped duplicate(s)"
                else -> "Nothing imported"
            }
            toast(msg)
            rebuild()
        }
    }

    override fun floatingButton(): View? = if (tab == 0) {
        smallFloatingTile("+ Add macro", primary = true) { edit(0) }
    } else null

    override fun content() = when (tab) {
        0 -> macros()
        1 -> log()
        else -> settings()
    }

    private fun sortedMacros(all: List<Macro>): List<Macro> = when (Store.sortMode(this)) {
        "name" -> all.sortedBy { it.name.lowercase() }
        "category" -> all.sortedWith(compareBy({ it.category.lowercase() }, { it.name.lowercase() }))
        "enabled" -> all.sortedWith(compareByDescending<Macro> { it.enabled }.thenBy { it.name.lowercase() })
        else -> all.sortedByDescending { it.createdAt }
    }

    private fun macros() {
        // Header row: "Macros" title + master toggle + search icon + 3-dot menu
        list.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(10), dp(2), dp(8))
            addView(label("Macros", 26f, TEXT, true), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(switch(Store.running(this@MainActivity)) { on ->
                Store.setRunning(this@MainActivity, on)
                MacroService.sync(this@MainActivity)
            })
            addView(icon(android.R.drawable.ic_menu_search, if (searchOpen) CHOSEN else TEXT, 22).apply {
                setPadding(dp(10), dp(4), dp(10), dp(4))
                layoutParams = LinearLayout.LayoutParams(dp(42), dp(38))
                isClickable = true
                setOnClickListener {
                    searchOpen = !searchOpen
                    if (searchOpen) {
                        focusSearchOnBuild = true
                    } else {
                        searchQuery = ""
                        hideKeyboard()
                    }
                    rebuild()
                }
            })
            val dots = label("⋮", 24f, TEXT, true).apply {
                gravity = Gravity.CENTER
                minWidth = dp(44)
                minHeight = dp(44)
                isClickable = true
                isFocusable = true
            }
            dots.setOnClickListener { showMacrosHeaderMenu(dots) }
            addView(dots)
        })

        // Inline search bar + separate collapsible category containers
        val resultsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val collapsedSet = Store.collapsedCategories(this)

        fun addCategoryContainer(title: String, items: List<Macro>, isPinnedGroup: Boolean = false) {
            val collapseKey = if (isPinnedGroup) "__pinned__" else title
            val isCollapsed = collapseKey in collapsedSet && searchQuery.isBlank()
            val container = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = glass(22, Glass.PANEL)
                setPadding(dp(12), dp(8), dp(12), if (isCollapsed) dp(8) else dp(12))
            }
            // Collapsible category header with expand/collapse arrow indicator
            container.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(6), dp(6), dp(6), dp(6))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    Store.toggleCategoryCollapsed(this@MainActivity, collapseKey)
                    rebuild()
                }
                addView(label(if (isCollapsed) "▸" else "▾", 16f, if (isPinnedGroup) CHOSEN else ACCENT, true).apply {
                    setPadding(0, 0, dp(8), 0)
                })
                addView(
                    label(
                        if (isPinnedGroup) "📌  $title (${items.size})" else "$title (${items.size})",
                        14f,
                        if (isPinnedGroup) CHOSEN else ACCENT,
                        true
                    ),
                    LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                )
            }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

            if (!isCollapsed) {
                items.forEach { m ->
                    val triggers = m.triggers.joinToString(", ") {
                        describe(it, Catalog.triggerTitle(it.type))
                    }
                    val lastAct = formatLastActivated(m.lastActivatedAt)
                    val summary = if (triggers.isNotEmpty()) "$lastAct\n$triggers" else lastAct
                    val rightBox = LinearLayout(this).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        isClickable = true
                        addView(switch(m.enabled) { on ->
                            m.enabled = on
                            Store.put(this@MainActivity, m)
                            MacroService.schedule(this@MainActivity)
                        })
                        val rowDots = label("⋮", 24f, SECONDARY, true).apply {
                            gravity = Gravity.CENTER
                            minWidth = dp(48)
                            minHeight = dp(48)
                            setPadding(dp(14), dp(10), dp(10), dp(10))
                            isClickable = true
                            isFocusable = true
                        }
                        rowDots.setOnClickListener { showMacroRowMenu(rowDots, m) }
                        addView(rowDots)
                    }
                    container.entry(m.name, summary, rightBox) { edit(m.id) }
                }
            }
            resultsBox.addSpaced(container, 10)
        }

        fun renderList() {
            resultsBox.removeAllViews()
            val all = sortedMacros(Store.load(this))
            val q = searchQuery.trim().lowercase()
            val filtered = if (q.isEmpty()) all else all.filter { m ->
                m.name.lowercase().contains(q) ||
                    m.category.lowercase().contains(q) ||
                    m.triggers.any { it.type.lowercase().contains(q) || it.label.lowercase().contains(q) }
            }
            if (filtered.isEmpty()) {
                resultsBox.addSpaced(LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = glass(22, Glass.PANEL)
                    setPadding(dp(14), dp(14), dp(14), dp(14))
                    note(
                        if (all.isEmpty()) "No macros yet. Tap '+ Add macro' to create one."
                        else "No macros match '$searchQuery'."
                    )
                }, 8)
                return
            }
            // Pinned container at the very top (if any pinned macros)
            val pinned = filtered.filter { it.pinned }
            val unpinned = filtered.filter { !it.pinned }
            if (pinned.isNotEmpty()) {
                addCategoryContainer("Pinned", pinned, isPinnedGroup = true)
            }
            // Separate container per category with category name at the top (no category repeated on each row)
            val grouped = unpinned.groupBy { it.category }
            val orderedCategories = if (Store.sortMode(this) == "category") {
                grouped.keys.sortedBy { it.lowercase() }
            } else {
                grouped.keys.toList()
            }
            orderedCategories.forEach { cat ->
                grouped[cat]?.let { addCategoryContainer(cat, it) }
            }
        }

        if (searchOpen) {
            val searchBox = EditText(this).apply {
                hint = "Search macros or category..."
                setText(searchQuery)
                setSelection(searchQuery.length)
                isFocusable = true
                isFocusableInTouchMode = true
                setTextColor(TEXT)
                setHintTextColor(SECONDARY)
                background = glass(16, Glass.WELL)
                setPadding(dp(14), dp(10), dp(14), dp(10))
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                    override fun afterTextChanged(s: Editable?) {
                        searchQuery = s?.toString() ?: ""
                        renderList()
                    }
                })
            }
            list.addSpaced(searchBox, 4)
            if (focusSearchOnBuild) {
                focusSearchOnBuild = false
                searchBox.postDelayed({
                    searchBox.requestFocus()
                    searchBox.setSelection(searchBox.text.length)
                    val imm = getSystemService(InputMethodManager::class.java)
                    imm?.showSoftInput(searchBox, InputMethodManager.SHOW_IMPLICIT)
                }, 80)
            }
        }

        list.addView(resultsBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        renderList()
    }

    private fun hideKeyboard() {
        currentFocus?.let { v ->
            getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(v.windowToken, 0)
        }
    }

    private fun showMacrosHeaderMenu(anchor: View) {
        val all = Store.load(this)
        val anyEnabled = all.any { it.enabled }
        val entries = listOf(
            PopupEntry(
                title = if (anyEnabled) "Disable all macros" else "Enable all macros",
                enabled = all.isNotEmpty()
            ) {
                val target = !anyEnabled
                val updated = all.onEach { it.enabled = target }
                Store.saveAll(this, updated)
                MacroService.schedule(this)
                toast(if (target) "All macros enabled" else "All macros disabled")
                rebuild()
            },
            PopupEntry("Import macros") {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                try {
                    startActivityForResult(intent, REQ_IMPORT_FILE)
                } catch (_: Exception) {
                    toast("No file picker available")
                }
            },
            PopupEntry("Export macros", enabled = all.isNotEmpty()) {
                showSelectMacrosDialog("Export Macros", all, "Export") { chosen ->
                    val archive = Store.exportMacrosArchive(chosen)
                    pendingExportData = archive
                    val fileName = if (chosen.size == 1) {
                        "${chosen[0].name.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "macro" }}${Store.MACROX_EXT}"
                    } else {
                        "macrox_${chosen.size}_macros${Store.MACROX_EXT}"
                    }
                    val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = Store.MACROX_MIME
                        putExtra(Intent.EXTRA_TITLE, fileName)
                    }
                    try {
                        startActivityForResult(intent, REQ_EXPORT_FILE)
                    } catch (_: Exception) {
                        shareMacros(chosen)
                    }
                }
            },
            PopupEntry("Share macros", enabled = all.isNotEmpty()) {
                showSelectMacrosDialog("Share Macros", all, "Share") { chosen ->
                    shareMacros(chosen)
                }
            },
            PopupEntry("Sort") { showSortPopup() },
        )
        showAnchoredGlassMenu(anchor, entries)
    }

    private fun showMacroRowMenu(anchor: View, m: Macro) {
        val entries = listOf(
            PopupEntry("Edit") { edit(m.id) },
            PopupEntry(if (m.pinned) "Unpin from top" else "Pin to top", color = CHOSEN) {
                m.pinned = !m.pinned
                Store.put(this, m)
                toast(if (m.pinned) "Pinned to top" else "Unpinned")
                rebuild()
            },
            PopupEntry("Select category") {
                showCategoryPicker(m.category) { picked ->
                    m.category = picked
                    Store.put(this, m)
                    toast("Category: $picked")
                    rebuild()
                }
            },
            PopupEntry("Share macro") { shareMacros(listOf(m)) },
            PopupEntry("Clone macro") {
                val copy = m.cloneCopy()
                Store.put(this, copy)
                MacroService.schedule(this)
                toast("Cloned as '${copy.name}'")
                rebuild()
            },
            PopupEntry("Delete macro", color = DANGER) {
                showGlassConfirm("Delete macro", "Delete '${m.name}'?", "Delete", DANGER) {
                    Store.delete(this, m.id)
                    MacroService.schedule(this)
                    rebuild()
                }
            },
            PopupEntry("Test macro", enabled = m.actions.isNotEmpty()) {
                Engine.run(this, m, false)
            },
            PopupEntry(if (m.enabled) "Disable" else "Enable", color = if (m.enabled) SECONDARY else CHOSEN) {
                m.enabled = !m.enabled
                Store.put(this, m)
                MacroService.schedule(this)
                rebuild()
            },
        )
        showAnchoredGlassMenu(anchor, entries)
    }

    private fun showSortPopup() {
        val current = Store.sortMode(this)
        val modes = listOf(
            "name" to "By name (A–Z)",
            "date" to "By date added",
            "category" to "By category",
            "enabled" to "Enabled first",
        )
        showGlassPopup(
            title = "Sort Macros",
            entries = modes.map { (key, title) ->
                PopupEntry(
                    title = if (key == current) "✓  $title" else title,
                    color = if (key == current) CHOSEN else TEXT,
                ) {
                    Store.setSortMode(this, key)
                    rebuild()
                }
            }
        )
    }

    private fun showImportDialog() {
        showGlassPopup(
            title = "Import Macros",
            entries = listOf(
                PopupEntry("Pick .macrox file") {
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                    }
                    try {
                        startActivityForResult(intent, REQ_IMPORT_FILE)
                    } catch (_: Exception) {
                        toast("No file picker available")
                    }
                },
                PopupEntry("Paste .macrox data") {
                    val box = EditText(this).apply {
                        hint = "Paste Macrox archive content"
                        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        minLines = 5
                        gravity = Gravity.TOP or Gravity.START
                        setTextColor(TEXT)
                        setHintTextColor(SECONDARY)
                        background = glass(14, Glass.WELL)
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                    }
                    showGlassContentDialog(
                        title = "Import .macrox Data",
                        content = box,
                        positiveText = "Continue",
                        onPositive = {
                            val text = box.text.toString()
                            if (text.isBlank()) return@showGlassContentDialog false
                            handleImportPayload(text)
                            true
                        },
                        negativeText = "Cancel",
                    )
                },
            )
        )
    }

    private fun showSelectMacrosDialog(title: String, macros: List<Macro>, actionLabel: String, onDone: (List<Macro>) -> Unit) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val checks = macros.map { m ->
            glassCheckBox("${m.name} (${m.category})", checked = true)
                .apply { tag = m }
                .also { box.addView(it) }
        }
        val sv = ScrollView(this).apply { addView(box) }
        showGlassContentDialog(
            title = title,
            content = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                addView(sv, LinearLayout.LayoutParams(MATCH_PARENT, if (macros.size > 7) dp(320) else WRAP_CONTENT))
            },
            positiveText = actionLabel,
            onPositive = {
                val chosen = checks.filter { it.isChecked }.map { it.tag as Macro }
                if (chosen.isEmpty()) {
                    toast("Select at least one macro")
                    false
                } else {
                    onDone(chosen)
                    true
                }
            },
            negativeText = "Cancel",
        )
    }

    private fun shareMacros(macros: List<Macro>) {
        try {
            val uri = MacroxFileProvider.createShareUri(this, macros)
            val label = if (macros.size == 1) "${macros[0].name}.macrox" else "${macros.size} macros (.macrox)"
            val send = Intent(Intent.ACTION_SEND).apply {
                type = Store.MACROX_MIME
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, label)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(send, "Share $label"))
        } catch (e: Exception) {
            toast("Share failed: ${e.message ?: "error"}")
        }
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
        card {
            entry(
                "Permissions",
                if (bankOk) "Banking-safe • Tap to manage" else "Review optional permissions",
                label(
                    if (permissionsExpanded) "▾" else "▸",
                    18f,
                    if (bankOk) SUCCESS else 0xFFFFB74D.toInt(),
                    true
                ).apply { setPadding(dp(8), 0, dp(4), 0) }
            ) {
                permissionsExpanded = !permissionsExpanded
                rebuild()
            }
            if (permissionsExpanded) {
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
    }

    private fun LinearLayout.permission(title: String, why: String, given: Boolean, ask: Intent) =
        entry(title, why, label(if (given) "On" else "Allow", 14f, if (given) SECONDARY else CHOSEN, true)) {
            try { startActivity(ask) } catch (e: Exception) {
                showGlassPopup("Open Settings", listOf(PopupEntry("OK") {}))
            }
        }

    override fun bottomBar(): View = LinearLayout(this).apply {
        background = glass(20, Glass.PANEL)
        setPadding(dp(4), dp(3), dp(4), dp(3))
        listOf("Macros" to R.drawable.ic_macros, "Log" to R.drawable.ic_log, "Settings" to R.drawable.ic_settings)
            .forEachIndexed { index, (name, res) ->
                val active = index == tab
                val color = if (active) CHOSEN else SECONDARY
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                    if (active) background = glass(14, Glass.KEY, lit = false)
                    isClickable = true
                    isFocusable = true
                    addView(icon(res, color, 18))
                    addView(label(name, 10f, color, active).apply {
                        gravity = Gravity.CENTER
                        maxLines = 1
                    }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                        topMargin = dp(1)
                    })
                    setOnClickListener { tab = index; rebuild() }
                }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                    marginStart = dp(2)
                    marginEnd = dp(2)
                })
            }
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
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
