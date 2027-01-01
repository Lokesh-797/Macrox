package com.lokesh.macrox

import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Toast

/** MacroDroid-inspired editor (Triggers, Actions, Constraints, Local Variables) with Macrox dark glass look. */
class EditActivity : Screen() {
    private lateinit var macro: Macro
    private lateinit var name: EditText
    private var reorderTriggers = false
    private var reorderActions = false

    private val triggerTone = intArrayOf(0xFA5B1F26.toInt(), 0xFA3D1318.toInt(), 0xFA4C181E.toInt())
    private val triggerHeaderTone = intArrayOf(0xFF8C2D36.toInt(), 0xFF73222A.toInt(), 0xFF631C23.toInt())
    private val actionTone = intArrayOf(0xFA143866.toInt(), 0xFA0E2647.toInt(), 0xFA123159.toInt())
    private val actionHeaderTone = intArrayOf(0xFF1D569E.toInt(), 0xFF174580.toInt(), 0xFF143B6E.toInt())
    private val constraintTone = intArrayOf(0xFA16472E.toInt(), 0xFA0F301F.toInt(), 0xFA133D28.toInt())
    private val constraintHeaderTone = intArrayOf(0xFF236E45.toInt(), 0xFF1B5736.toInt(), 0xFF164A2E.toInt())
    private val warningTone = intArrayOf(0xFA7A2F7F.toInt(), 0xFA5B2160.toInt(), 0xFA6B2870.toInt())
    private val varsBarTone = intArrayOf(0xFF146B6E.toInt(), 0xFF0E4F52.toInt(), 0xFF115E61.toInt())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getLongExtra("id", 0)
        macro = savedInstanceState?.getString("macro")?.let { Macro.from(org.json.JSONObject(it)) }
            ?: Store.load(this).firstOrNull { it.id == id } ?: Macro()
        name = EditText(this).apply {
            hint = "Macro name"
            setText(macro.name)
            textSize = 17f
            setTextColor(TEXT)
            setHintTextColor(SECONDARY)
            background = glass(16, Glass.WELL)
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        rebuild()
    }

    override fun onResume() {
        super.onResume()
        if (::macro.isInitialized) rebuild()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        macro.name = name.text.toString()
        outState.putString("macro", macro.json().toString())
    }

    private val saved get() = Store.load(this).any { it.id == macro.id }

    override fun bottomBar(): View = label(
        if (macro.variables.isEmpty()) "Local Variables"
        else "Local Variables (${macro.variables.size})",
        15f, TEXT, true
    ).apply {
        gravity = Gravity.CENTER
        setPadding(dp(16), dp(12), dp(16), dp(12))
        background = glass(18, Glass.PANEL, tone = varsBarTone)
        isClickable = true
        isFocusable = true
        setOnClickListener { showLocalVariablesDialog() }
    }

    override fun content() {
        header(if (saved) "Edit macro" else "New macro", back = true)
        (name.parent as? ViewGroup)?.removeView(name)
        list.addSpaced(name, 8)

        triggersSection()
        actionsSection()
        constraintsSection()

        list.addSpaced(button("Save", primary = true) { save() }, 20)
        if (macro.actions.isNotEmpty()) {
            list.addSpaced(button("Test actions now") { Engine.run(this, named(), false) }, 8)
        }
        if (saved) {
            list.addSpaced(button("Delete macro", color = DANGER) {
                AlertDialog.Builder(this).setMessage("Delete this macro?")
                    .setPositiveButton("Delete") { _, _ ->
                        Store.delete(this, macro.id)
                        MacroService.schedule(this)
                        finish()
                    }
                    .setNegativeButton("Cancel", null).showGlass()
            }, 8)
        }
    }

    private class Choice(
        val type: String,
        val title: String,
        val category: String,
        val input: Input,
        val needsAccessibility: Boolean = false,
    )

    private fun sectionCard(
        title: String,
        cardTone: IntArray,
        headerTone: IntArray,
        showReorder: Boolean = false,
        reordering: Boolean = false,
        onToggleReorder: (() -> Unit)? = null,
        onAdd: () -> Unit,
        body: LinearLayout.() -> Unit,
    ) {
        list.addSpaced(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glass(20, Glass.PANEL, tone = cardTone)
            // Colored header bar
            addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = glass(18, Glass.PANEL, tone = headerTone)
                setPadding(dp(14), dp(8), dp(10), dp(8))
                addView(label(title, 16f, TEXT, true), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                if (showReorder && onToggleReorder != null) {
                    addView(label(if (reordering) "✓" else "⇅", 18f, if (reordering) CHOSEN else TEXT, true).apply {
                        gravity = Gravity.CENTER
                        setPadding(dp(10), dp(4), dp(10), dp(4))
                        isClickable = true
                        setOnClickListener { onToggleReorder() }
                    })
                }
                addView(label("+", 22f, TEXT, true).apply {
                    gravity = Gravity.CENTER
                    setPadding(dp(10), dp(2), dp(10), dp(2))
                    isClickable = true
                    setOnClickListener { onAdd() }
                })
            }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

            // Section body
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(10), dp(8), dp(10), dp(12))
                body()
            }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }, 12)
    }

    private fun triggersSection() {
        val choices = Trigger.values().map { Choice(it.name, it.title, it.category, it.input) }
        sectionCard(
            title = "Triggers",
            cardTone = triggerTone,
            headerTone = triggerHeaderTone,
            showReorder = macro.triggers.size > 1,
            reordering = reorderTriggers,
            onToggleReorder = { reorderTriggers = !reorderTriggers; rebuild() },
            onAdd = {
                showCategorizedPicker("Add Trigger", choices) { chosen ->
                    ask(chosen) { value, label ->
                        macro.triggers.add(Item(chosen.type, value, label))
                        rebuild()
                    }
                }
            }
        ) {
            if (macro.triggers.isEmpty()) {
                addSpaced(label("No Triggers", 14f, SECONDARY).apply { gravity = Gravity.CENTER }, 6)
            }
            macro.triggers.forEachIndexed { index, item ->
                val title = choices.firstOrNull { it.type == item.type }?.title ?: item.type
                val subtitle = formatItemSubtitle(item)
                addSpaced(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    alpha = if (item.enabled) 1f else 0.45f
                    addView(LinearLayout(context).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(10), dp(8), dp(8), dp(8))
                        background = glass(14)
                        isClickable = true
                        setOnClickListener { showTriggerOptions(index, item, title) }
                        addView(LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            addView(label(title, 15f, TEXT, true))
                            if (subtitle.isNotEmpty()) addView(label(subtitle, 12f, SECONDARY))
                        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                        if (reorderTriggers) {
                            reorderButtons(macro.triggers, index)
                        } else {
                            addView(label("⋮", 18f, SECONDARY, true).apply {
                                setPadding(dp(10), dp(4), dp(6), dp(4))
                            })
                        }
                    }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

                    // Per-trigger constraints indented with connector line (like Image 2)
                    item.constraints.forEachIndexed { cIdx, cItem ->
                        val cTitle = Condition.values().firstOrNull { it.name == cItem.type }?.title ?: cItem.type
                        val cSub = formatItemSubtitle(cItem)
                        addView(LinearLayout(context).apply {
                            gravity = Gravity.CENTER_VERTICAL
                            setPadding(dp(16), dp(4), dp(8), dp(2))
                            addView(label("└ ", 16f, 0xFF7AD68B.toInt(), true))
                            addView(label(
                                listOf(cTitle, cSub).filter { it.isNotEmpty() }.joinToString(" "),
                                13f, 0xFFB8E8C1.toInt(), true
                            ), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                            addView(label("✕", 14f, SECONDARY).apply {
                                setPadding(dp(8), dp(4), dp(4), dp(4))
                                setOnClickListener { item.constraints.removeAt(cIdx); rebuild() }
                            })
                        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
                    }
                }, 6)
            }
        }
    }

    private fun actionsSection() {
        val choices = Action.values().map { Choice(it.name, it.title, it.category, it.input, it.needsAccessibility) }
        val accessibilityOn = MacroAccessibilityService.isEnabled(this)
        sectionCard(
            title = "Actions",
            cardTone = actionTone,
            headerTone = actionHeaderTone,
            showReorder = macro.actions.size > 1,
            reordering = reorderActions,
            onToggleReorder = { reorderActions = !reorderActions; rebuild() },
            onAdd = {
                showCategorizedPicker("Add Action", choices) { chosen ->
                    ask(chosen) { value, label ->
                        macro.actions.add(Item(chosen.type, value, label))
                        rebuild()
                    }
                }
            }
        ) {
            if (macro.actions.isEmpty()) {
                addSpaced(label("No Actions", 14f, SECONDARY).apply { gravity = Gravity.CENTER }, 6)
            }
            macro.actions.forEachIndexed { index, item ->
                val actionDef = Action.values().firstOrNull { it.name == item.type }
                val title = actionDef?.title ?: item.type
                val subtitle = formatItemSubtitle(item)
                val needsWarn = (actionDef?.needsAccessibility == true) && !accessibilityOn

                addSpaced(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    alpha = if (item.enabled) 1f else 0.45f
                    if (needsWarn) {
                        background = glass(14, Glass.PANEL, tone = warningTone)
                    } else {
                        background = glass(14)
                    }
                    setPadding(dp(10), dp(8), dp(8), dp(8))
                    isClickable = true
                    setOnClickListener { showActionOptions(index, item, title, needsWarn) }

                    addView(LinearLayout(context).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        addView(LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            addView(label(title, 15f, TEXT, true))
                            if (subtitle.isNotEmpty()) addView(label(subtitle, 12f, if (needsWarn) TEXT else SECONDARY))
                        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))

                        if (reorderActions) {
                            reorderButtons(macro.actions, index)
                        } else {
                            if (needsWarn) {
                                addView(label("⚠", 18f, 0xFFFFE082.toInt(), true).apply {
                                    setPadding(dp(6), 0, dp(6), 0)
                                })
                            }
                            addView(label("✕", 16f, if (needsWarn) TEXT else SECONDARY).apply {
                                setPadding(dp(8), dp(4), dp(4), dp(4))
                                setOnClickListener { macro.actions.removeAt(index); rebuild() }
                            })
                        }
                    }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

                    if (needsWarn) {
                        addView(label(
                            "Requires optional Macrox Accessibility option in Settings. Tap to open (keep OFF for strict banking/UPI apps).",
                            12f, 0xFFF3E5F5.toInt()
                        ).apply {
                            setPadding(0, dp(4), 0, 0)
                            setOnClickListener { openAccessibilitySettings() }
                        })
                    }
                }, 6)
            }
        }
    }

    private fun constraintsSection() {
        val choices = Condition.values().map { Choice(it.name, it.title, it.category, it.input) }
        sectionCard(
            title = "Constraints",
            cardTone = constraintTone,
            headerTone = constraintHeaderTone,
            onAdd = {
                showCategorizedPicker("Add Constraint", choices) { chosen ->
                    ask(chosen) { value, label ->
                        macro.conditions.add(Item(chosen.type, value, label))
                        rebuild()
                    }
                }
            }
        ) {
            if (macro.conditions.isEmpty()) {
                addSpaced(label("No Constraints", 14f, 0xFFD0F0D5.toInt()).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, dp(6), 0, dp(4))
                }, 4)
            }
            macro.conditions.forEachIndexed { index, item ->
                val title = choices.firstOrNull { it.type == item.type }?.title ?: item.type
                val subtitle = formatItemSubtitle(item)
                addSpaced(LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(10), dp(8), dp(8), dp(8))
                    background = glass(14)
                    addView(LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(label(title, 15f, TEXT, true))
                        if (subtitle.isNotEmpty()) addView(label(subtitle, 12f, SECONDARY))
                    }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                    addView(label("✕", 16f, SECONDARY).apply {
                        setPadding(dp(8), dp(4), dp(4), dp(4))
                        setOnClickListener { macro.conditions.removeAt(index); rebuild() }
                    })
                }, 6)
            }
        }
    }

    private fun LinearLayout.reorderButtons(items: MutableList<Item>, index: Int) {
        if (index > 0) {
            addView(label("↑", 18f, CHOSEN, true).apply {
                setPadding(dp(8), dp(2), dp(8), dp(2))
                setOnClickListener {
                    val tmp = items[index - 1]
                    items[index - 1] = items[index]
                    items[index] = tmp
                    rebuild()
                }
            })
        }
        if (index < items.lastIndex) {
            addView(label("↓", 18f, CHOSEN, true).apply {
                setPadding(dp(8), dp(2), dp(8), dp(2))
                setOnClickListener {
                    val tmp = items[index + 1]
                    items[index + 1] = items[index]
                    items[index] = tmp
                    rebuild()
                }
            })
        }
    }

    private fun showTriggerOptions(index: Int, item: Item, title: String) {
        val options = arrayOf(
            if (item.enabled) "Disable trigger" else "Enable trigger",
            "Add constraint to this trigger",
            "Delete trigger",
        )
        AlertDialog.Builder(this).setTitle(title)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> { item.enabled = !item.enabled; rebuild() }
                    1 -> {
                        val cChoices = Condition.values().map { Choice(it.name, it.title, it.category, it.input) }
                        showCategorizedPicker("Add Trigger Constraint", cChoices) { chosen ->
                            ask(chosen) { v, l ->
                                item.constraints.add(Item(chosen.type, v, l))
                                rebuild()
                            }
                        }
                    }
                    2 -> { macro.triggers.removeAt(index); rebuild() }
                }
            }.showGlass()
    }

    private fun showActionOptions(index: Int, item: Item, title: String, needsWarn: Boolean) {
        val options = mutableListOf(
            if (item.enabled) "Disable action" else "Enable action",
            "Delete action",
        )
        if (needsWarn) options.add(0, "Open Accessibility Settings")
        AlertDialog.Builder(this).setTitle(title)
            .setItems(options.toTypedArray()) { _, which ->
                val picked = options[which]
                when (picked) {
                    "Open Accessibility Settings" -> openAccessibilitySettings()
                    "Disable action", "Enable action" -> { item.enabled = !item.enabled; rebuild() }
                    "Delete action" -> { macro.actions.removeAt(index); rebuild() }
                }
            }.showGlass()
    }

    private fun openAccessibilitySettings() {
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (_: Exception) {
            toast("Open Accessibility in your phone Settings")
        }
    }

    /** Categorized, searchable picker matching MacroDroid's Add Action / Add Trigger screens (Images 4 & 5). */
    private fun showCategorizedPicker(title: String, choices: List<Choice>, onPick: (Choice) -> Unit) {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        val search = EditText(this).apply {
            hint = "Search..."
            setTextColor(TEXT)
            setHintTextColor(SECONDARY)
            background = glass(14, Glass.WELL)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val sv = ScrollView(this).apply { addView(body) }
        container.addView(search, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(8) })
        container.addView(sv, LinearLayout.LayoutParams(MATCH_PARENT, dp(380)))

        val dialog = AlertDialog.Builder(this)
            .setTitle(title)
            .setView(container)
            .setNegativeButton("Close", null)
            .showGlass()

        fun render(query: String) {
            body.removeAllViews()
            val q = query.trim().lowercase()
            val filtered = if (q.isEmpty()) choices else choices.filter {
                it.title.lowercase().contains(q) || it.category.lowercase().contains(q)
            }
            if (filtered.isEmpty()) {
                body.addView(label("No matches", 14f, SECONDARY).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, dp(24), 0, dp(24))
                })
                return
            }
            filtered.groupBy { it.category }.toSortedMap().forEach { (cat, group) ->
                body.addView(label(cat, 13f, CHOSEN, true).apply {
                    setPadding(dp(6), dp(12), dp(6), dp(4))
                })
                group.forEach { ch ->
                    body.addView(LinearLayout(this).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(12), dp(10), dp(10), dp(10))
                        background = glass(14)
                        isClickable = true
                        setOnClickListener {
                            dialog.dismiss()
                            onPick(ch)
                        }
                        addView(label(ch.title, 15f, TEXT), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                        if (ch.needsAccessibility) {
                            addView(label("A11y", 11f, 0xFFFFE082.toInt(), true).apply {
                                setPadding(dp(6), 0, dp(4), 0)
                            })
                        }
                        addView(label("›", 20f, SECONDARY))
                    }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(4) })
                }
            }
        }

        render("")
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = render(s?.toString() ?: "")
        })
    }

    private fun showLocalVariablesDialog() {
        val options = macro.variables.map { "${it.name} = ${it.value}" }.toMutableList()
        options.add(0, "+ Add variable")
        AlertDialog.Builder(this).setTitle("Local Variables")
            .setItems(options.toTypedArray()) { _, i ->
                if (i == 0) editVarDialog(null) else editVarDialog(macro.variables[i - 1])
            }
            .setNegativeButton("Close", null).showGlass()
    }

    private fun editVarDialog(existing: LocalVar?) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        val nameBox = EditText(this).apply {
            hint = "Variable name (e.g. msg)"
            setText(existing?.name ?: "")
            setTextColor(TEXT); setHintTextColor(SECONDARY)
        }
        val valBox = EditText(this).apply {
            hint = "Value"
            setText(existing?.value ?: "")
            setTextColor(TEXT); setHintTextColor(SECONDARY)
        }
        layout.addView(nameBox)
        layout.addView(valBox)
        val b = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Add Variable" else "Edit Variable")
            .setView(layout)
            .setPositiveButton("Save") { _, _ ->
                val k = nameBox.text.toString().trim()
                val v = valBox.text.toString()
                if (k.isNotEmpty()) {
                    if (existing != null) {
                        existing.name = k; existing.value = v
                    } else {
                        macro.variables.add(LocalVar(k, v))
                    }
                    rebuild()
                }
            }
            .setNegativeButton("Cancel", null)
        if (existing != null) {
            b.setNeutralButton("Delete") { _, _ ->
                macro.variables.remove(existing)
                rebuild()
            }
        }
        b.showGlass()
    }

    private fun ask(choice: Choice, done: (String, String) -> Unit) {
        when (choice.input) {
            Input.NONE -> done("", "")
            Input.TIME -> time(choice.title) { done(it, "") }
            Input.DAY_TIME -> dayTimeDialog(done)
            Input.TIME_RANGE -> time("From") { from -> time("To") { to -> done("$from-$to", "") } }
            Input.PERCENT -> number(choice.title, "0 to 100", 0..100) { done(it, "") }
            Input.DURATION -> durationDialog(done)
            Input.TEXT -> text(choice.title, "Use {varName} for local variables", InputType.TYPE_CLASS_TEXT) { done(it, "") }
            Input.POINT -> pointDialog(done)
            Input.PIN -> text("PIN Unlock (optional)", "4–8 digits (stored redacted in logs)",
                InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD) { done(it, "PIN configured") }
            Input.VAR -> varActionDialog(done)
            Input.APP -> app(done)
        }
    }

    private fun dayTimeDialog(done: (String, String) -> Unit) {
        TimePickerDialog(this, { _, h, m ->
            val layout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(8), dp(16), dp(8))
            }
            val secBox = EditText(this).apply {
                hint = "Seconds (0–59, optional)"
                inputType = InputType.TYPE_CLASS_NUMBER
                setTextColor(TEXT); setHintTextColor(SECONDARY)
            }
            layout.addView(secBox)
            val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            val checks = days.mapIndexed { idx, d ->
                CheckBox(this).apply {
                    text = d; isChecked = true; setTextColor(TEXT)
                    tag = idx + 1
                }.also { layout.addView(it) }
            }
            AlertDialog.Builder(this)
                .setTitle("Days & Seconds")
                .setView(ScrollView(this).apply { addView(layout) })
                .setPositiveButton("OK") { _, _ ->
                    val s = secBox.text.toString().toIntOrNull()?.coerceIn(0, 59) ?: 0
                    val chosenDays = checks.filter { it.isChecked }.map { it.tag as Int }.toSet()
                    val value = DayTimeSpec.format(h, m, s, if (chosenDays.isEmpty()) (1..7).toSet() else chosenDays)
                    done(value, "")
                }
                .setNegativeButton("Cancel", null)
                .showGlass()
        }, 0, 25, true).apply { setTitle("Select time") }.show()
    }

    private fun durationDialog(done: (String, String) -> Unit) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        val numBox = EditText(this).apply {
            hint = "Duration (e.g. 2, 10, 20)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText("2")
            setTextColor(TEXT); setHintTextColor(SECONDARY)
        }
        val group = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        val rSec = RadioButton(this).apply { text = "Sec"; isChecked = true; setTextColor(TEXT); id = View.generateViewId() }
        val rMin = RadioButton(this).apply { text = "Min"; setTextColor(TEXT); id = View.generateViewId() }
        val rHr = RadioButton(this).apply { text = "Hr"; setTextColor(TEXT); id = View.generateViewId() }
        group.addView(rSec); group.addView(rMin); group.addView(rHr)
        layout.addView(numBox)
        layout.addView(group)
        AlertDialog.Builder(this).setTitle("Wait duration").setView(layout)
            .setPositiveButton("OK") { _, _ ->
                val n = numBox.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 1
                val unit = when (group.checkedRadioButtonId) {
                    rMin.id -> "m"
                    rHr.id -> "h"
                    else -> "s"
                }
                done("$n$unit", "")
            }
            .setNegativeButton("Cancel", null).showGlass()
    }

    private fun pointDialog(done: (String, String) -> Unit) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        val xBox = EditText(this).apply { hint = "X (e.g. 540)"; inputType = InputType.TYPE_CLASS_NUMBER; setTextColor(TEXT); setHintTextColor(SECONDARY) }
        val yBox = EditText(this).apply { hint = "Y (e.g. 585)"; inputType = InputType.TYPE_CLASS_NUMBER; setTextColor(TEXT); setHintTextColor(SECONDARY) }
        layout.addView(xBox); layout.addView(yBox)
        AlertDialog.Builder(this).setTitle("Click Coordinates (x,y)").setView(layout)
            .setPositiveButton("OK") { _, _ ->
                val x = xBox.text.toString().toIntOrNull()
                val y = yBox.text.toString().toIntOrNull()
                if (x != null && y != null) done("$x,$y", "Click ($x,$y)")
                else toast("Enter valid X and Y numbers")
            }
            .setNegativeButton("Cancel", null).showGlass()
    }

    private fun varActionDialog(done: (String, String) -> Unit) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        val kBox = EditText(this).apply { hint = "Variable name"; setTextColor(TEXT); setHintTextColor(SECONDARY) }
        val vBox = EditText(this).apply { hint = "New value"; setTextColor(TEXT); setHintTextColor(SECONDARY) }
        layout.addView(kBox); layout.addView(vBox)
        AlertDialog.Builder(this).setTitle("Set Local Variable").setView(layout)
            .setPositiveButton("OK") { _, _ ->
                val k = kBox.text.toString().trim()
                if (k.isNotEmpty()) done("$k=${vBox.text}", "$k = ${vBox.text}")
            }
            .setNegativeButton("Cancel", null).showGlass()
    }

    private fun time(title: String, done: (String) -> Unit) = TimePickerDialog(this,
        { _, h, m -> done("%02d:%02d".format(java.util.Locale.US, h, m)) }, 8, 0, true)
        .apply { setTitle(title) }.show()

    private fun text(title: String, hint: String, type: Int, done: (String) -> Unit) {
        val box = EditText(this).apply { this.hint = hint; inputType = type; setTextColor(TEXT); setHintTextColor(SECONDARY) }
        AlertDialog.Builder(this).setTitle(title).setView(box)
            .setPositiveButton("OK") { _, _ -> box.text.toString().trim().let { if (it.isNotEmpty()) done(it) } }
            .setNegativeButton("Cancel", null).showGlass()
    }

    private fun number(title: String, hint: String, range: IntRange, done: (String) -> Unit) =
        text(title, hint, InputType.TYPE_CLASS_NUMBER) {
            val n = it.toIntOrNull()
            if (n != null && n in range) done(n.toString())
            else toast("Enter a number from ${range.first} to ${range.last}")
        }

    private fun app(done: (String, String) -> Unit) {
        val launchable = packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName to it.loadLabel(packageManager).toString() }
            .distinctBy { it.first }.sortedBy { it.second.lowercase() }
        AlertDialog.Builder(this).setTitle("Choose an app")
            .setItems(launchable.map { it.second }.toTypedArray()) { _, i -> done(launchable[i].first, launchable[i].second) }
            .showGlass()
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    private fun named() = macro.also { it.name = name.text.toString().trim().ifEmpty { "My macro" } }

    private fun save() {
        if (macro.triggers.isEmpty() || macro.actions.isEmpty()) return toast("Add at least one trigger and one action")
        Store.put(this, named())
        MacroService.sync(this)
        finish()
    }
}
