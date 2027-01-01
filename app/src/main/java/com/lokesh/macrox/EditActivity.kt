package com.lokesh.macrox

import android.annotation.SuppressLint
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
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

/** MacroDroid-inspired editor with Image 1 glass popups, Image 3 outer boxes, drag-to-reorder, and floating Save tile. */
class EditActivity : Screen() {
    private lateinit var macro: Macro
    private lateinit var name: EditText

    private val triggerHeaderTone = intArrayOf(0xFF8C2D36.toInt(), 0xFF73222A.toInt(), 0xFF631C23.toInt())
    private val actionHeaderTone = intArrayOf(0xFF1D569E.toInt(), 0xFF174580.toInt(), 0xFF143B6E.toInt())
    private val constraintHeaderTone = intArrayOf(0xFF236E45.toInt(), 0xFF1B5736.toInt(), 0xFF164A2E.toInt())
    private val warningTone = intArrayOf(0xFA7A2F7F.toInt(), 0xFA5B2160.toInt(), 0xFA6B2870.toInt())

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

    override fun floatingButton(): View = smallFloatingTile("Save", primary = true) { save() }

    override fun content() {
        // Header with Back arrow, title, and top-right 3-dot menu
        list.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(10), dp(2), dp(8))
            addView(label("‹", 34f, TEXT).apply {
                setPadding(0, 0, dp(16), dp(4))
                isClickable = true
                setOnClickListener { finish() }
            })
            addView(label(if (saved) "Edit macro" else "New macro", 24f, TEXT, true),
                LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            val dots = label("⋮", 24f, TEXT, true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(4), dp(12), dp(4))
                isClickable = true
                isFocusable = true
            }
            dots.setOnClickListener { showEditorMenu(dots) }
            addView(dots)
        })

        // Name field + small category badge
        (name.parent as? ViewGroup)?.removeView(name)
        list.addSpaced(name, 6)
        list.addSpaced(label("Category: ${macro.category}", 12f, CHOSEN, true).apply {
            setPadding(dp(10), dp(2), dp(10), dp(2))
            isClickable = true
            setOnClickListener {
                showCategoryPicker(macro.category) { picked ->
                    macro.category = picked
                    rebuild()
                }
            }
        }, 6)

        triggersSection()
        actionsSection()
        constraintsSection()
    }

    private fun showEditorMenu(anchor: View) {
        val entries = listOf(
            PopupEntry("Select category") {
                showCategoryPicker(macro.category) { picked ->
                    macro.category = picked
                    toast("Category: $picked")
                    rebuild()
                }
            },
            PopupEntry("Share macro") {
                shareMacro(named())
            },
            PopupEntry("Clone macro") {
                val copy = named().cloneCopy()
                Store.put(this, copy)
                MacroService.schedule(this)
                toast("Cloned as '${copy.name}'")
                finish()
            },
            PopupEntry("Delete macro", enabled = saved, color = DANGER) {
                showGlassConfirm("Delete macro", "Delete '${named().name}'?", "Delete", DANGER) {
                    Store.delete(this, macro.id)
                    MacroService.schedule(this)
                    finish()
                }
            },
            PopupEntry("Test macro", enabled = macro.actions.isNotEmpty()) {
                Engine.run(this, named(), false)
            },
            PopupEntry(
                if (macro.variables.isEmpty()) "Local variables"
                else "Local variables (${macro.variables.size})"
            ) {
                showLocalVariablesDialog()
            },
        )
        showAnchoredGlassMenu(anchor, entries)
    }

    private fun shareMacro(m: Macro) {
        val json = Store.exportMacrosJson(listOf(m))
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Macrox: ${m.name}")
            putExtra(Intent.EXTRA_TEXT, json)
        }
        startActivity(Intent.createChooser(send, "Share macro"))
    }

    private class Choice(
        val type: String,
        val title: String,
        val category: String,
        val input: Input,
        val needsAccessibility: Boolean = false,
    )

    /** Outer big box uses Image 3 dark blue Glass.PANEL; title header tile stays color-coded like Image 2. */
    private fun sectionCard(
        title: String,
        headerTone: IntArray,
        onAdd: () -> Unit,
        body: LinearLayout.() -> Unit,
    ) {
        list.addSpaced(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glass(22, Glass.PANEL)
            // Colored header title tile
            addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = glass(18, Glass.PANEL, tone = headerTone)
                setPadding(dp(14), dp(8), dp(10), dp(8))
                addView(label(title, 16f, TEXT, true), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                addView(label("+", 22f, TEXT, true).apply {
                    gravity = Gravity.CENTER
                    setPadding(dp(10), dp(2), dp(10), dp(2))
                    isClickable = true
                    setOnClickListener { onAdd() }
                })
            }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

            // Section items container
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
            headerTone = triggerHeaderTone,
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
                addSpaced(label("No Triggers", 14f, SECONDARY).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, dp(6), 0, dp(4))
                }, 4)
            }
            val itemsBox = this
            macro.triggers.forEachIndexed { index, item ->
                val choice = choices.firstOrNull { it.type == item.type }
                val title = choice?.title ?: item.type
                val subtitle = formatItemSubtitle(item)
                val row = LinearLayout(context)
                row.apply {
                    orientation = LinearLayout.VERTICAL
                    alpha = if (item.enabled) 1f else 0.45f
                    val tile = LinearLayout(context).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(10), dp(8), dp(6), dp(8))
                        background = glass(14)
                        isClickable = true
                        setOnClickListener { showItemPopup("trigger", macro.triggers, index, item, choice, title) }
                        addView(LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            addView(label(title, 15f, TEXT, true))
                            if (subtitle.isNotEmpty()) addView(label(subtitle, 12f, SECONDARY))
                        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                        if (macro.triggers.size > 1) {
                            addView(dragHandle(itemsBox, macro.triggers, row))
                        }
                    }
                    addView(tile, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

                    // Per-trigger constraints indented with connector line
                    item.constraints.forEachIndexed { cIdx, cItem ->
                        val cTitle = Condition.values().firstOrNull { it.name == cItem.type }?.title ?: cItem.type
                        val cSub = formatItemSubtitle(cItem)
                        addView(LinearLayout(context).apply {
                            gravity = Gravity.CENTER_VERTICAL
                            setPadding(dp(16), dp(4), dp(8), dp(2))
                            addView(label("└ ", 16f, SUCCESS, true))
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
                }
                addSpaced(row, 6)
            }
        }
    }

    private fun actionsSection() {
        val choices = Action.values().map { Choice(it.name, it.title, it.category, it.input, it.needsAccessibility) }
        val accessibilityOn = MacroAccessibilityService.isEnabled(this)
        sectionCard(
            title = "Actions",
            headerTone = actionHeaderTone,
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
                addSpaced(label("No Actions", 14f, SECONDARY).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, dp(6), 0, dp(4))
                }, 4)
            }
            val itemsBox = this
            macro.actions.forEachIndexed { index, item ->
                val actionDef = Action.values().firstOrNull { it.name == item.type }
                val choice = choices.firstOrNull { it.type == item.type }
                val title = actionDef?.title ?: item.type
                val subtitle = formatItemSubtitle(item)
                val needsWarn = (actionDef?.needsAccessibility == true) && !accessibilityOn

                val row = LinearLayout(context)
                row.apply {
                    orientation = LinearLayout.VERTICAL
                    alpha = if (item.enabled) 1f else 0.45f
                    background = if (needsWarn) glass(14, Glass.PANEL, tone = warningTone) else glass(14)
                    setPadding(dp(10), dp(8), dp(6), dp(8))
                    isClickable = true
                    setOnClickListener { showItemPopup("action", macro.actions, index, item, choice, title, needsWarn) }

                    addView(LinearLayout(context).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        addView(LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            addView(label(title, 15f, TEXT, true))
                            if (subtitle.isNotEmpty()) addView(label(subtitle, 12f, if (needsWarn) TEXT else SECONDARY))
                        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                        if (needsWarn) {
                            addView(label("⚠", 18f, 0xFFFFE082.toInt(), true).apply {
                                setPadding(dp(6), 0, dp(4), 0)
                            })
                        }
                        if (macro.actions.size > 1) {
                            addView(dragHandle(itemsBox, macro.actions, row))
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
                }
                addSpaced(row, 6)
            }
        }
    }

    private fun constraintsSection() {
        val choices = Condition.values().map { Choice(it.name, it.title, it.category, it.input) }
        sectionCard(
            title = "Constraints",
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
                addSpaced(label("No Constraints", 14f, SECONDARY).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, dp(6), 0, dp(4))
                }, 4)
            }
            val itemsBox = this
            macro.conditions.forEachIndexed { index, item ->
                val choice = choices.firstOrNull { it.type == item.type }
                val title = choice?.title ?: item.type
                val subtitle = formatItemSubtitle(item)
                val row = LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    alpha = if (item.enabled) 1f else 0.45f
                    setPadding(dp(10), dp(8), dp(6), dp(8))
                    background = glass(14)
                    isClickable = true
                    setOnClickListener { showItemPopup("constraint", macro.conditions, index, item, choice, title) }
                    addView(LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(label(title, 15f, TEXT, true))
                        if (subtitle.isNotEmpty()) addView(label(subtitle, 12f, SECONDARY))
                    }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                    if (macro.conditions.size > 1) {
                        addView(dragHandle(itemsBox, macro.conditions, this@apply))
                    }
                }
                addSpaced(row, 6)
            }
        }
    }

    /** Touch drag handle to smoothly drag-reorder items inside Triggers/Actions/Constraints. */
    @SuppressLint("ClickableViewAccessibility")
    private fun dragHandle(container: LinearLayout, backingList: MutableList<Item>, rowView: View): View =
        label("≡", 22f, SECONDARY, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(2), dp(8), dp(2))
            var startY = 0f
            var currentIndex = -1
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        scroll.requestDisallowInterceptTouchEvent(true)
                        startY = event.rawY
                        currentIndex = container.indexOfChild(rowView)
                        rowView.elevation = dp(10).toFloat()
                        rowView.alpha = 0.88f
                        rowView.scaleX = 1.02f
                        rowView.scaleY = 1.02f
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (currentIndex < 0) return@setOnTouchListener false
                        val dy = event.rawY - startY
                        rowView.translationY = dy
                        val draggedCenter = rowView.top + rowView.height / 2f + dy
                        if (currentIndex > 0) {
                            val prev = container.getChildAt(currentIndex - 1)
                            if (draggedCenter < prev.top + prev.height / 2f) {
                                swap(container, backingList, currentIndex, currentIndex - 1)
                                startY -= prev.height + dp(6)
                                rowView.translationY = event.rawY - startY
                                currentIndex--
                            }
                        }
                        if (currentIndex < container.childCount - 1) {
                            val next = container.getChildAt(currentIndex + 1)
                            if (draggedCenter > next.top + next.height / 2f) {
                                swap(container, backingList, currentIndex, currentIndex + 1)
                                startY += next.height + dp(6)
                                rowView.translationY = event.rawY - startY
                                currentIndex++
                            }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        scroll.requestDisallowInterceptTouchEvent(false)
                        rowView.translationY = 0f
                        rowView.elevation = 0f
                        rowView.scaleX = 1f
                        rowView.scaleY = 1f
                        rebuild()
                        true
                    }
                    else -> false
                }
            }
        }

    private fun swap(container: LinearLayout, backingList: MutableList<Item>, from: Int, to: Int) {
        if (from !in backingList.indices || to !in backingList.indices) return
        val tmpItem = backingList[from]
        backingList[from] = backingList[to]
        backingList[to] = tmpItem
        val v = container.getChildAt(from)
        container.removeViewAt(from)
        container.addView(v, to)
    }

    /** Centered Image 1 popup when clicking any added trigger/action/constraint. */
    private fun showItemPopup(
        kind: String,
        items: MutableList<Item>,
        index: Int,
        item: Item,
        choice: Choice?,
        title: String,
        needsWarn: Boolean = false,
    ) {
        val canPaste = Store.hasCopied(kind)
        val entries = mutableListOf<PopupEntry>()
        if (needsWarn) {
            entries.add(PopupEntry("Open Accessibility Settings", color = 0xFFFFE082.toInt()) {
                openAccessibilitySettings()
            })
        }
        entries.add(PopupEntry("Edit", enabled = choice != null && choice.input != Input.NONE) {
            if (choice != null) {
                ask(choice) { v, l ->
                    items[index] = item.copy(value = v, label = l)
                    rebuild()
                }
            }
        })
        if (kind == "trigger") {
            entries.add(PopupEntry("Add constraint") {
                val cChoices = Condition.values().map { Choice(it.name, it.title, it.category, it.input) }
                showCategorizedPicker("Add Trigger Constraint", cChoices) { chosen ->
                    ask(chosen) { v, l ->
                        item.constraints.add(Item(chosen.type, v, l))
                        rebuild()
                    }
                }
            })
        }
        entries.add(PopupEntry(if (item.enabled) "Disable" else "Enable") {
            item.enabled = !item.enabled
            rebuild()
        })
        entries.add(PopupEntry("Copy") {
            Store.copyItem(kind, item)
            toast("Copied")
        })
        entries.add(PopupEntry("Paste", enabled = canPaste) {
            Store.copiedItem?.let {
                items.add(index + 1, it.deepCopy())
                rebuild()
                toast("Pasted")
            }
        })
        entries.add(PopupEntry("Delete", color = DANGER) {
            items.removeAt(index)
            rebuild()
        })
        showGlassPopup(title, entries)
    }

    private fun openAccessibilitySettings() {
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (_: Exception) {
            toast("Open Accessibility in your phone Settings")
        }
    }

    /** Categorized, searchable picker in Image 1 glass popup style. */
    private fun showCategorizedPicker(title: String, choices: List<Choice>, onPick: (Choice) -> Unit) {
        val container = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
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

        val dialog = showGlassContentDialog(title = title, content = container, negativeText = "Close", widthFraction = 0.88f)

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
                body.addView(label(cat, 12f, CHOSEN, true).apply {
                    setPadding(dp(6), dp(10), dp(6), dp(4))
                })
                group.forEachIndexed { idx, ch ->
                    if (idx > 0) {
                        body.addView(View(this).apply {
                            setBackgroundColor(DIVIDER)
                            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 1)
                        })
                    }
                    body.addView(LinearLayout(this).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(10), dp(11), dp(8), dp(11))
                        isClickable = true
                        setOnClickListener {
                            dialog.dismiss()
                            onPick(ch)
                        }
                        addView(label(ch.title, 15f, TEXT, true), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                        if (ch.needsAccessibility) {
                            addView(label("A11y", 11f, 0xFFFFE082.toInt(), true).apply {
                                setPadding(dp(6), 0, dp(4), 0)
                            })
                        }
                    }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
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
        val entries = mutableListOf<PopupEntry>()
        entries.add(PopupEntry("+ Add variable", color = CHOSEN) { editVarDialog(null) })
        macro.variables.forEach { v ->
            entries.add(PopupEntry("${v.name} = ${v.value}") { editVarDialog(v) })
        }
        showGlassPopup("Local Variables", entries)
    }

    private fun editVarDialog(existing: LocalVar?) {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val nameBox = EditText(this).apply {
            hint = "Variable name (e.g. msg)"
            setText(existing?.name ?: "")
            setTextColor(TEXT); setHintTextColor(SECONDARY)
            background = glass(14, Glass.WELL)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val valBox = EditText(this).apply {
            hint = "Value"
            setText(existing?.value ?: "")
            setTextColor(TEXT); setHintTextColor(SECONDARY)
            background = glass(14, Glass.WELL)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        layout.addView(nameBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(8) })
        layout.addView(valBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        showGlassContentDialog(
            title = if (existing == null) "Add Variable" else "Edit Variable",
            content = layout,
            positiveText = "Save",
            onPositive = {
                val k = nameBox.text.toString().trim()
                val v = valBox.text.toString()
                if (k.isNotEmpty()) {
                    if (existing != null) { existing.name = k; existing.value = v }
                    else macro.variables.add(LocalVar(k, v))
                    rebuild()
                    true
                } else false
            },
            negativeText = "Cancel",
            neutralText = if (existing != null) "Delete" else null,
            onNeutral = if (existing != null) { { macro.variables.remove(existing); rebuild() } } else null,
        )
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
            Input.PIN -> text("PIN Unlock (optional)", "4–8 digits (redacted in logs)",
                InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD) { done(it, "PIN configured") }
            Input.VAR -> varActionDialog(done)
            Input.APP -> app(done)
        }
    }

    private fun dayTimeDialog(done: (String, String) -> Unit) {
        TimePickerDialog(this, { _, h, m ->
            val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val secBox = EditText(this).apply {
                hint = "Seconds (0–59, optional)"
                inputType = InputType.TYPE_CLASS_NUMBER
                setTextColor(TEXT); setHintTextColor(SECONDARY)
                background = glass(14, Glass.WELL)
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            layout.addView(secBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(8) })
            val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            val checks = days.mapIndexed { idx, d ->
                CheckBox(this).apply {
                    text = d; isChecked = true; setTextColor(TEXT)
                    tag = idx + 1
                }.also { layout.addView(it) }
            }
            showGlassContentDialog(
                title = "Days & Seconds",
                content = ScrollView(this).apply { addView(layout) },
                positiveText = "OK",
                onPositive = {
                    val s = secBox.text.toString().toIntOrNull()?.coerceIn(0, 59) ?: 0
                    val chosenDays = checks.filter { it.isChecked }.map { it.tag as Int }.toSet()
                    val value = DayTimeSpec.format(h, m, s, if (chosenDays.isEmpty()) (1..7).toSet() else chosenDays)
                    done(value, "")
                    true
                },
                negativeText = "Cancel",
            )
        }, 0, 25, true).apply { setTitle("Select time") }.show()
    }

    private fun durationDialog(done: (String, String) -> Unit) {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val numBox = EditText(this).apply {
            hint = "Duration (e.g. 2, 10, 20)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText("2")
            setTextColor(TEXT); setHintTextColor(SECONDARY)
            background = glass(14, Glass.WELL)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val group = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL; gravity = Gravity.CENTER }
        val rSec = RadioButton(this).apply { text = "Sec"; isChecked = true; setTextColor(TEXT); id = View.generateViewId() }
        val rMin = RadioButton(this).apply { text = "Min"; setTextColor(TEXT); id = View.generateViewId() }
        val rHr = RadioButton(this).apply { text = "Hr"; setTextColor(TEXT); id = View.generateViewId() }
        group.addView(rSec); group.addView(rMin); group.addView(rHr)
        layout.addView(numBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(8) })
        layout.addView(group)
        showGlassContentDialog(
            title = "Wait duration",
            content = layout,
            positiveText = "OK",
            onPositive = {
                val n = numBox.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 1
                val unit = when (group.checkedRadioButtonId) {
                    rMin.id -> "m"
                    rHr.id -> "h"
                    else -> "s"
                }
                done("$n$unit", "")
                true
            },
            negativeText = "Cancel",
        )
    }

    private fun pointDialog(done: (String, String) -> Unit) {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val xBox = EditText(this).apply {
            hint = "X (e.g. 540)"; inputType = InputType.TYPE_CLASS_NUMBER
            setTextColor(TEXT); setHintTextColor(SECONDARY)
            background = glass(14, Glass.WELL); setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val yBox = EditText(this).apply {
            hint = "Y (e.g. 585)"; inputType = InputType.TYPE_CLASS_NUMBER
            setTextColor(TEXT); setHintTextColor(SECONDARY)
            background = glass(14, Glass.WELL); setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        layout.addView(xBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(8) })
        layout.addView(yBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        showGlassContentDialog(
            title = "Click Coordinates",
            content = layout,
            positiveText = "OK",
            onPositive = {
                val x = xBox.text.toString().toIntOrNull()
                val y = yBox.text.toString().toIntOrNull()
                if (x != null && y != null) { done("$x,$y", "Click ($x,$y)"); true }
                else { toast("Enter valid X and Y numbers"); false }
            },
            negativeText = "Cancel",
        )
    }

    private fun varActionDialog(done: (String, String) -> Unit) {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val kBox = EditText(this).apply {
            hint = "Variable name"; setTextColor(TEXT); setHintTextColor(SECONDARY)
            background = glass(14, Glass.WELL); setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val vBox = EditText(this).apply {
            hint = "New value"; setTextColor(TEXT); setHintTextColor(SECONDARY)
            background = glass(14, Glass.WELL); setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        layout.addView(kBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(8) })
        layout.addView(vBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        showGlassContentDialog(
            title = "Set Local Variable",
            content = layout,
            positiveText = "OK",
            onPositive = {
                val k = kBox.text.toString().trim()
                if (k.isNotEmpty()) { done("$k=${vBox.text}", "$k = ${vBox.text}"); true } else false
            },
            negativeText = "Cancel",
        )
    }

    private fun time(title: String, done: (String) -> Unit) = TimePickerDialog(this,
        { _, h, m -> done("%02d:%02d".format(java.util.Locale.US, h, m)) }, 8, 0, true)
        .apply { setTitle(title) }.show()

    private fun text(title: String, hint: String, type: Int, done: (String) -> Unit) {
        val box = EditText(this).apply {
            this.hint = hint; inputType = type
            setTextColor(TEXT); setHintTextColor(SECONDARY)
            background = glass(14, Glass.WELL); setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        showGlassContentDialog(
            title = title,
            content = box,
            positiveText = "OK",
            onPositive = {
                val v = box.text.toString().trim()
                if (v.isNotEmpty()) { done(v); true } else false
            },
            negativeText = "Cancel",
        )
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
        val entries = launchable.map { (pkg, label) -> PopupEntry(label) { done(pkg, label) } }
        showGlassPopup("Choose an app", entries)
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
