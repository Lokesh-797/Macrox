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

    private val triggerHeaderTone = intArrayOf(0x808C2D36.toInt(), 0x8073222A.toInt(), 0x80631C23.toInt())
    private val actionHeaderTone = intArrayOf(0x801D569E.toInt(), 0x80174580.toInt(), 0x80143B6E.toInt())
    private val constraintHeaderTone = intArrayOf(0x80236E45.toInt(), 0x801B5736.toInt(), 0x80164A2E.toInt())
    private val itemTileTone = intArrayOf(0x802C4266.toInt(), 0x80243756.toInt(), 0x8020314D.toInt())
    private val warningTone = intArrayOf(0xCC7A2F7F.toInt(), 0xCC5B2160.toInt(), 0xCC6B2870.toInt())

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
        try {
            val uri = MacroxFileProvider.createShareUri(this, listOf(m))
            val send = Intent(Intent.ACTION_SEND).apply {
                type = Store.MACROX_MIME
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "${m.name}${Store.MACROX_EXT}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(send, "Share ${m.name}.macrox"))
        } catch (e: Exception) {
            toast("Share failed: ${e.message ?: "error"}")
        }
    }

    private class Choice(
        val type: String,
        val title: String,
        val category: String,
        val input: Input,
        val needsAccessibility: Boolean = false,
        val icon: String = "",
    )

    /** Outer big box uses Image 3 dark blue Glass.PANEL; title header tile is 50% transparent color-coded. */
    private fun sectionCard(
        kind: String,
        title: String,
        headerTone: IntArray,
        backingList: MutableList<Item>,
        onAdd: () -> Unit,
        body: LinearLayout.() -> Unit,
    ) {
        val canPaste = Store.hasCopied(this, kind)
        list.addSpaced(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glass(22, Glass.PANEL)
            // 50% transparent colored header title tile
            addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = glass(18, Glass.PANEL, tone = headerTone)
                setPadding(dp(14), dp(8), dp(8), dp(8))
                addView(label(title, 16f, TEXT, true), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                if (canPaste) {
                    addView(label("Paste", 13f, CHOSEN, true).apply {
                        gravity = Gravity.CENTER
                        background = glass(12, Glass.KEY, tone = itemTileTone)
                        setPadding(dp(10), dp(4), dp(10), dp(4))
                        isClickable = true
                        setOnClickListener {
                            Store.copiedItem(this@EditActivity)?.let {
                                backingList.add(it.deepCopy())
                                toast("Pasted into $title")
                                rebuild()
                            }
                        }
                    }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginEnd = dp(6) })
                }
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

    private fun isDuplicate(list: List<Item>, type: String, value: String, label: String): Boolean =
        list.any { it.type == type && it.value == value && it.label == label }

    private fun triggersSection() {
        val choices = Catalog.triggers.map { Choice(it.type, it.title, it.category, it.input, it.needsAccessibility, it.icon) }
        sectionCard(
            kind = "trigger",
            title = "Triggers",
            headerTone = triggerHeaderTone,
            backingList = macro.triggers,
            onAdd = {
                showCategorizedPicker("Add Trigger", Catalog.triggerCategories, choices) { chosen, dismissPicker ->
                    ask(chosen) { value, label ->
                        val actualType = if (chosen.type == "TRG_POWER_EVENT") value else chosen.type
                        val actualVal = if (chosen.type == "TRG_POWER_EVENT") "" else value
                        if (isDuplicate(macro.triggers, actualType, actualVal, label)) {
                            toast("Trigger already added")
                        } else {
                            macro.triggers.add(Item(actualType, actualVal, label))
                            dismissPicker()
                            rebuild()
                        }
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
                val title = choice?.title ?: Catalog.triggerTitle(item.type)
                val subtitle = formatItemSubtitle(item)
                val row = LinearLayout(context)
                row.apply {
                    orientation = LinearLayout.VERTICAL
                    alpha = if (item.enabled) 1f else 0.45f
                    val tile = LinearLayout(context).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(10), dp(8), dp(6), dp(8))
                        background = glass(14, tone = itemTileTone)
                        isClickable = true
                        setOnClickListener { showItemPopup("trigger", macro.triggers, index, item, choice, title) }
                        addView(LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            addView(label(title, 15f, TEXT, true))
                            if (subtitle.isNotEmpty()) addView(label(subtitle, 12f, SECONDARY))
                        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                        if (macro.triggers.size > 1) {
                            addView(dragHandle(itemsBox, macro.triggers, index, row))
                        }
                    }
                    addView(tile, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

                    // Per-trigger constraints indented with connector line
                    item.constraints.forEachIndexed { cIdx, cItem ->
                        val cTitle = Catalog.constraintTitle(cItem.type)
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
        val choices = Catalog.actions.map { Choice(it.type, it.title, it.category, it.input, it.needsAccessibility) }
        val accessibilityOn = MacroAccessibilityService.isEnabled(this)
        sectionCard(
            kind = "action",
            title = "Actions",
            headerTone = actionHeaderTone,
            backingList = macro.actions,
            onAdd = {
                showCategorizedPicker("Add Action", Catalog.actionCategories, choices) { chosen, dismissPicker ->
                    ask(chosen) { value, label ->
                        if (isDuplicate(macro.actions, chosen.type, value, label)) {
                            toast("Action already added")
                        } else {
                            macro.actions.add(Item(chosen.type, value, label))
                            dismissPicker()
                            rebuild()
                        }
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
                val choice = choices.firstOrNull { it.type == item.type }
                val actionDef = Action.values().firstOrNull { it.name == item.type }
                val title = choice?.title ?: Catalog.actionTitle(item.type)
                val subtitle = formatItemSubtitle(item)
                val needsWarn = ((actionDef?.needsAccessibility == true) || (choice?.needsAccessibility == true)) && !accessibilityOn

                val row = LinearLayout(context)
                row.apply {
                    orientation = LinearLayout.VERTICAL
                    alpha = if (item.enabled) 1f else 0.45f
                    background = if (needsWarn) glass(14, Glass.PANEL, tone = warningTone) else glass(14, tone = itemTileTone)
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
                            addView(dragHandle(itemsBox, macro.actions, index, row))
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
        val choices = Catalog.constraints.map { Choice(it.type, it.title, it.category, it.input, it.needsAccessibility) }
        sectionCard(
            kind = "constraint",
            title = "Constraints",
            headerTone = constraintHeaderTone,
            backingList = macro.conditions,
            onAdd = {
                showCategorizedPicker("Add Constraint", Catalog.constraintCategories, choices) { chosen, dismissPicker ->
                    ask(chosen) { value, label ->
                        if (isDuplicate(macro.conditions, chosen.type, value, label)) {
                            toast("Constraint already added")
                        } else {
                            macro.conditions.add(Item(chosen.type, value, label))
                            dismissPicker()
                            rebuild()
                        }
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
                val title = choice?.title ?: Catalog.constraintTitle(item.type)
                val subtitle = formatItemSubtitle(item)
                val row = LinearLayout(context)
                row.apply {
                    gravity = Gravity.CENTER_VERTICAL
                    alpha = if (item.enabled) 1f else 0.45f
                    setPadding(dp(10), dp(8), dp(6), dp(8))
                    background = glass(14, tone = itemTileTone)
                    isClickable = true
                    setOnClickListener { showItemPopup("constraint", macro.conditions, index, item, choice, title) }
                    addView(LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(label(title, 15f, TEXT, true))
                        if (subtitle.isNotEmpty()) addView(label(subtitle, 12f, SECONDARY))
                    }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                    if (macro.conditions.size > 1) {
                        addView(dragHandle(itemsBox, macro.conditions, index, row))
                    }
                }
                addSpaced(row, 6)
            }
        }
    }

    /**
     * Crash-proof touch drag handle: never removes/re-adds views during ACTION_MOVE.
     * Translates sibling rows visually during drag and commits the list reorder safely on drop.
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun dragHandle(container: LinearLayout, backingList: MutableList<Item>, startIndex: Int, rowView: View): View =
        label("≡", 22f, SECONDARY, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(4), dp(8), dp(4))
            var downY = 0f
            var targetIndex = startIndex
            var dragging = false
            val gap = dp(6).toFloat()

            fun resetTranslations() {
                for (i in 0 until container.childCount) {
                    val child = container.getChildAt(i)
                    child.translationY = 0f
                    child.elevation = 0f
                    child.scaleX = 1f
                    child.scaleY = 1f
                    if (child === rowView) child.alpha = 1f
                }
            }

            setOnTouchListener { _, event ->
                val count = container.childCount
                if (count != backingList.size || startIndex !in 0 until count) return@setOnTouchListener false
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        scroll.requestDisallowInterceptTouchEvent(true)
                        downY = event.rawY
                        targetIndex = startIndex
                        dragging = true
                        rowView.elevation = dp(10).toFloat()
                        rowView.scaleX = 1.02f
                        rowView.scaleY = 1.02f
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (!dragging) return@setOnTouchListener false
                        val dy = event.rawY - downY
                        rowView.translationY = dy
                        val draggedCenter = rowView.top + rowView.height / 2f + dy
                        var newTarget = startIndex
                        if (dy < 0f) {
                            for (i in startIndex - 1 downTo 0) {
                                val sib = container.getChildAt(i)
                                if (draggedCenter < sib.top + sib.height / 2f) newTarget = i
                            }
                        } else if (dy > 0f) {
                            for (i in startIndex + 1 until count) {
                                val sib = container.getChildAt(i)
                                if (draggedCenter > sib.top + sib.height / 2f) newTarget = i
                            }
                        }
                        targetIndex = newTarget
                        val shift = rowView.height + gap
                        for (i in 0 until count) {
                            if (i == startIndex) continue
                            val sib = container.getChildAt(i)
                            sib.translationY = when {
                                targetIndex < startIndex && i in targetIndex until startIndex -> shift
                                targetIndex > startIndex && i in (startIndex + 1)..targetIndex -> -shift
                                else -> 0f
                            }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        scroll.requestDisallowInterceptTouchEvent(false)
                        if (!dragging) return@setOnTouchListener false
                        dragging = false
                        val finalTarget = targetIndex.coerceIn(0, backingList.lastIndex)
                        if (finalTarget != startIndex && event.actionMasked == MotionEvent.ACTION_UP) {
                            val moved = backingList.removeAt(startIndex)
                            backingList.add(finalTarget, moved)
                            // Rebuild directly without resetting translations first (prevents 1-frame snap-back flicker)
                            rebuild()
                        } else {
                            resetTranslations()
                        }
                        true
                    }
                    else -> false
                }
            }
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
        val canPaste = Store.hasCopied(this, kind)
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
                val cChoices = Catalog.constraints.map { Choice(it.type, it.title, it.category, it.input, it.needsAccessibility) }
                showCategorizedPicker("Add Trigger Constraint", Catalog.constraintCategories, cChoices) { chosen, dismissPicker ->
                    ask(chosen) { v, l ->
                        if (isDuplicate(item.constraints, chosen.type, v, l)) {
                            toast("Constraint already added on this trigger")
                        } else {
                            item.constraints.add(Item(chosen.type, v, l))
                            dismissPicker()
                            rebuild()
                        }
                    }
                }
            })
        }
        entries.add(PopupEntry(if (item.enabled) "Disable" else "Enable") {
            item.enabled = !item.enabled
            rebuild()
        })
        entries.add(PopupEntry("Copy") {
            Store.copyItem(this, kind, item)
            toast("Copied! Paste available on ${kind.replaceFirstChar { it.uppercase() }}s bar")
            rebuild()
        })
        entries.add(PopupEntry("Paste", enabled = canPaste) {
            Store.copiedItem(this)?.let {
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

    /**
     * Collapsible categorized & searchable picker (no help ? or 3-dot buttons).
     * Categories start collapsed and expand/hide on tap; search auto-expands matches.
     */
    private fun showCategorizedPicker(
        title: String,
        categoryOrder: List<String>,
        choices: List<Choice>,
        onPick: (Choice, () -> Unit) -> Unit,
    ) {
        val container = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val search = EditText(this).apply {
            hint = "Search..."
            setTextColor(TEXT)
            setHintTextColor(SECONDARY)
            background = glass(14, Glass.WELL)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, dp(10), 0)
        }
        val sv = ScrollView(this).apply {
            scrollBarStyle = View.SCROLLBARS_OUTSIDE_OVERLAY
            addView(body)
        }
        container.addView(search, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(8) })
        container.addView(sv, LinearLayout.LayoutParams(MATCH_PARENT, dp(420)))

        val dialog = showGlassContentDialog(
            title = title,
            content = container,
            negativeText = "Close",
            widthFraction = 0.84f,
            forceFullWidth = false,
        )

        val expanded = mutableSetOf<String>()
        val twoColCategories = setOf("Applications", "Battery/Power")
        val dismissPicker: () -> Unit = { if (dialog.isShowing) dialog.dismiss() }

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
            val grouped = filtered.groupBy { it.category }
            val orderedCats = (categoryOrder + grouped.keys.filter { it !in categoryOrder }).filter { it in grouped }
            orderedCats.forEach { cat ->
                val group = grouped[cat] ?: return@forEach
                val isOpen = q.isNotEmpty() || cat in expanded
                // Collapsible category header row
                body.addView(LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    background = glass(14, Glass.KEY, tone = itemTileTone)
                    setPadding(dp(12), dp(11), dp(12), dp(11))
                    isClickable = true
                    setOnClickListener {
                        if (q.isEmpty()) {
                            if (!expanded.add(cat)) expanded.remove(cat)
                            render(query)
                        }
                    }
                    addView(label(if (isOpen) "▾" else "▸", 15f, CHOSEN, true).apply {
                        setPadding(0, 0, dp(10), 0)
                    })
                    addView(label(cat, 15f, TEXT, true), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                    addView(label("${group.size}", 12f, SECONDARY, true))
                }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(6) })

                if (isOpen) {
                    if (cat in twoColCategories) {
                        // 2-column grid with icons & clean dividers
                        group.chunked(2).forEachIndexed { rIdx, pair ->
                            if (rIdx > 0) {
                                body.addView(View(this).apply {
                                    setBackgroundColor(DIVIDER)
                                    layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 1)
                                })
                            }
                            val gridRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                            pair.forEachIndexed { cIdx, ch ->
                                if (cIdx == 1) {
                                    gridRow.addView(View(this).apply {
                                        setBackgroundColor(DIVIDER)
                                        layoutParams = LinearLayout.LayoutParams(1, MATCH_PARENT)
                                    })
                                }
                                gridRow.addView(LinearLayout(this).apply {
                                    orientation = LinearLayout.HORIZONTAL
                                    gravity = Gravity.CENTER_VERTICAL
                                    setPadding(dp(10), dp(12), dp(10), dp(12))
                                    isClickable = true
                                    setOnClickListener { onPick(ch, dismissPicker) }
                                    if (ch.icon.isNotEmpty()) {
                                        addView(label(ch.icon, 16f, CHOSEN, true).apply {
                                            setPadding(0, 0, dp(8), 0)
                                        })
                                    }
                                    addView(label(ch.title, 13f, TEXT, true), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                                }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                            }
                            if (pair.size == 1) {
                                gridRow.addView(View(this).apply {
                                    setBackgroundColor(DIVIDER)
                                    layoutParams = LinearLayout.LayoutParams(1, MATCH_PARENT)
                                })
                                gridRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
                            }
                            body.addView(gridRow, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
                        }
                    } else {
                        group.forEachIndexed { idx, ch ->
                            if (idx > 0) {
                                body.addView(View(this).apply {
                                    setBackgroundColor(DIVIDER)
                                    layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 1)
                                })
                            }
                            body.addView(LinearLayout(this).apply {
                                gravity = Gravity.CENTER_VERTICAL
                                setPadding(dp(22), dp(10), dp(10), dp(10))
                                isClickable = true
                                setOnClickListener { onPick(ch, dismissPicker) }
                                if (ch.icon.isNotEmpty()) {
                                    addView(label(ch.icon, 15f, CHOSEN, true).apply {
                                        setPadding(0, 0, dp(8), 0)
                                    })
                                }
                                addView(label(ch.title, 14f, TEXT, true), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                                if (ch.needsAccessibility) {
                                    addView(label("A11y", 11f, 0xFFFFE082.toInt(), true).apply {
                                        setPadding(dp(6), 0, dp(4), 0)
                                    })
                                }
                            }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
                        }
                    }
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

    /** Checks if a required system permission is enabled BEFORE adding the item. */
    private fun ensurePermissionFor(choice: Choice, onAllowed: () -> Unit) {
        val own = android.net.Uri.parse("package:$packageName")
        val nm = getSystemService(android.app.NotificationManager::class.java)
        val missing: Pair<String, Intent>? = when {
            choice.needsAccessibility && !MacroAccessibilityService.isEnabled(this) ->
                "Macrox Accessibility (optional — keep OFF for strict banking/UPI apps)" to
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            choice.type in setOf(Action.NOTIFY.name, "ACT_BUBBLE_NOTIF") && !nm.areNotificationsEnabled() ->
                "Notifications permission" to
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            choice.type == Action.BRIGHTNESS.name && !Settings.System.canWrite(this) ->
                "Modify system settings permission" to
                    Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, own)
            choice.type in setOf(Action.SOUND.name, Action.RING_VIBRATE.name, Action.SILENT.name, "ACT_DND") &&
                !nm.isNotificationPolicyAccessGranted ->
                "Do Not Disturb access" to
                    Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            choice.type in setOf(Action.OPEN_APP.name, Action.OPEN_URL.name) && !Settings.canDrawOverlays(this) ->
                "Display over other apps (needed to open apps/links from background)" to
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, own)
            else -> null
        }
        if (missing == null) {
            onAllowed()
            return
        }
        val (desc, settingsIntent) = missing
        showGlassConfirm(
            title = "Permission Required",
            message = "${choice.title} needs $desc.\nEnable it first so this macro works properly.",
            confirmText = "Open Settings",
            confirmColor = CHOSEN,
        ) {
            try { startActivity(settingsIntent) } catch (_: Exception) {
                toast("Open Settings to enable this permission")
            }
        }
    }

    private fun ask(choice: Choice, done: (String, String) -> Unit) {
        ensurePermissionFor(choice) {
            when (choice.type) {
                "TRG_APP_LAUNCHED" -> appLaunchedDialog(done)
                "TRG_POPUP_MESSAGE" -> popupMessageDialog(done)
                "TRG_SCREEN_CONTENT" -> screenContentDialog(done)
                "TRG_UI_CLICK" -> uiClickDialog(done)
                "TRG_BATTERY_LEVEL" -> batteryMetricDialog(isTemp = false, done = done)
                "TRG_BATTERY_TEMP" -> batteryMetricDialog(isTemp = true, done = done)
                "TRG_POWER_EVENT" -> powerEventDialog(done)
                "ACT_DISPLAY_DIALOG" -> displayDialogConfig(done)
                else -> when (choice.input) {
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
        }
    }

    /** Formats selected apps summary nicely. Empty list means All applications. */
    private fun appsSummary(labels: List<String>): String = when {
        labels.isEmpty() -> "All applications"
        labels.size <= 2 -> labels.joinToString(", ")
        else -> "${labels.size} apps"
    }

    /** Opens app picker IMMEDIATELY with loading spinner while fetching installed apps off the UI thread. */
    private fun showMultiAppPicker(
        initialSelected: Set<String>,
        onDone: (packages: List<String>, labels: List<String>) -> Unit,
    ) {
        val container = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val loadingBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(24), dp(12), dp(24))
            addView(android.widget.ProgressBar(this@EditActivity).apply {
                isIndeterminate = true
            }, LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginEnd = dp(12) })
            addView(label("Loading apps...", 15f, TEXT, true))
        }
        container.addView(loadingBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val selectedPkgs = initialSelected.toMutableSet()
        var allApps: List<Triple<String, String, android.graphics.drawable.Drawable?>> = emptyList()
        var allCheckedInitially = initialSelected.isEmpty()
        var updatingAll = false

        val dialog = showGlassContentDialog(
            title = "Select Applications",
            content = container,
            positiveText = "OK",
            onPositive = {
                if (selectedPkgs.isEmpty() || (allApps.isNotEmpty() && selectedPkgs.size == allApps.size)) {
                    onDone(emptyList(), emptyList())
                } else {
                    val chosen = allApps.filter { it.first in selectedPkgs }
                    onDone(chosen.map { it.first }, chosen.map { it.second })
                }
                true
            },
            negativeText = "Cancel",
            widthFraction = 0.84f,
            forceFullWidth = false,
        )

        Thread {
            val loaded = packageManager.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
            ).map {
                val pkg = it.activityInfo.packageName
                val label = it.loadLabel(packageManager).toString()
                val icon = try { it.loadIcon(packageManager) } catch (_: Exception) { null }
                Triple(pkg, label, icon)
            }.distinctBy { it.first }
                .sortedBy { it.second.lowercase() }

            runOnUiThread {
                if (!dialog.isShowing) return@runOnUiThread
                allApps = loaded
                if (allCheckedInitially) selectedPkgs.addAll(allApps.map { it.first })
                container.removeAllViews()

                val search = EditText(this).apply {
                    hint = "Search apps..."
                    setTextColor(TEXT); setHintTextColor(SECONDARY)
                    background = glass(14, Glass.WELL)
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                }
                val cbAll = glassCheckBox("All applications", allApps.isNotEmpty() && selectedPkgs.size == allApps.size)
                val listBox = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(0, 0, dp(10), 0)
                }
                val sv = ScrollView(this).apply {
                    scrollBarStyle = View.SCROLLBARS_OUTSIDE_OVERLAY
                    addView(listBox)
                }

                fun render(query: String) {
                    listBox.removeAllViews()
                    val q = query.trim().lowercase()
                    val filtered = if (q.isEmpty()) allApps else allApps.filter {
                        it.second.lowercase().contains(q) || it.first.lowercase().contains(q)
                    }
                    filtered.forEach { (pkg, appName, appIcon) ->
                        val row = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            setPadding(dp(2), dp(2), dp(2), dp(2))
                        }
                        val cb = glassCheckBox(appName, pkg in selectedPkgs)
                        cb.setOnCheckedChangeListener { _, checked ->
                            if (checked) selectedPkgs.add(pkg) else selectedPkgs.remove(pkg)
                            updatingAll = true
                            cbAll.isChecked = allApps.isNotEmpty() && selectedPkgs.size == allApps.size
                            updatingAll = false
                        }
                        val iconView = android.widget.ImageView(this).apply {
                            setImageDrawable(appIcon)
                            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                        }
                        row.addView(iconView, LinearLayout.LayoutParams(dp(26), dp(26)).apply {
                            marginStart = dp(4)
                            marginEnd = dp(8)
                        })
                        row.addView(cb, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                        row.setOnClickListener { cb.toggle() }
                        listBox.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
                    }
                }

                cbAll.setOnCheckedChangeListener { _, checked ->
                    if (updatingAll) return@setOnCheckedChangeListener
                    if (checked) {
                        selectedPkgs.addAll(allApps.map { it.first })
                    } else {
                        selectedPkgs.clear()
                    }
                    render(search.text.toString())
                }
                search.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                    override fun afterTextChanged(s: Editable?) = render(s?.toString() ?: "")
                })

                container.addView(search, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(6) })
                container.addView(cbAll, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
                container.addView(View(this).apply { setBackgroundColor(DIVIDER) },
                    LinearLayout.LayoutParams(MATCH_PARENT, 1).apply { topMargin = dp(2); bottomMargin = dp(4) })
                container.addView(sv, LinearLayout.LayoutParams(MATCH_PARENT, dp(340)))
                render("")
            }
        }.start()
    }

    /** Searchable Select Variable picker updated with Images 1–2 items (crossed-out items excluded). */
    private fun showMagicTextPicker(onInsert: (String) -> Unit) {
        val allVars = mutableListOf(
            "Application name" to "{app_name}",
            "Application package" to "{app_package}",
            "Trigger that fired" to "{trigger}",
            "Global Variable" to "{global_var}",
            "Variable Type" to "{var_type}",
            "Foreground app name" to "{foreground_app_name}",
            "Foreground app package" to "{foreground_app_package}",
            "Foreground app activity class" to "{foreground_app_activity}",
            "Current Brightness" to "{brightness}",
            "Current Brightness (Android 9+ alternative)" to "{brightness_alt}",
            "Screen timeout (seconds)" to "{screen_timeout}",
            "Current battery %" to "{battery}",
            "Battery temperature °C" to "{battery_temp}",
            "Battery current now (mA)" to "{battery_current}",
            "Battery voltage (V)" to "{battery_voltage}",
            "Power (On/Off)" to "{power_state}",
            "Clipboard text" to "{clipboard}",
            "Current IP address" to "{ip_address}",
            "Current IP address (V6)" to "{ipv6_address}",
            "Wifi SSID" to "{wifi_ssid}",
            "Wifi signal strength" to "{wifi_rssi}",
            "Wifi MAC address" to "{wifi_mac}",
            "Day of the month" to "{day_of_month}",
            "Month" to "{month_name}",
            "Month (as digit)" to "{month}",
            "Year" to "{year}",
            "Hour of day" to "{hour}",
            "Hour of day (12h)" to "{hour_12}",
            "Minute" to "{minute}",
            "Second" to "{second}",
            "am/pm" to "{am_pm}",
            "System time" to "{system_time}",
        )
        macro.variables.forEach { v ->
            allVars.add(0, "Local: ${v.name} (${v.value})" to "{${v.name}}")
        }

        val container = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val search = EditText(this).apply {
            hint = "Search variable..."
            setTextColor(TEXT); setHintTextColor(SECONDARY)
            background = glass(14, Glass.WELL)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val listBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, dp(10), 0)
        }
        val sv = ScrollView(this).apply {
            scrollBarStyle = View.SCROLLBARS_OUTSIDE_OVERLAY
            addView(listBox)
        }
        container.addView(search, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(8) })
        container.addView(sv, LinearLayout.LayoutParams(MATCH_PARENT, dp(380)))

        val dialog = showGlassContentDialog(
            title = "Select Variable",
            content = container,
            negativeText = "Cancel",
            widthFraction = 0.78f,
            forceFullWidth = false,
        )

        fun render(q: String) {
            listBox.removeAllViews()
            val query = q.trim().lowercase()
            val filtered = if (query.isEmpty()) allVars else allVars.filter {
                it.first.lowercase().contains(query) || it.second.lowercase().contains(query)
            }
            if (filtered.isEmpty()) {
                listBox.addView(label("No matches", 14f, SECONDARY).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, dp(20), 0, dp(20))
                })
                return
            }
            filtered.forEachIndexed { idx, (name, token) ->
                if (idx > 0) listBox.addView(View(this).apply {
                    setBackgroundColor(DIVIDER)
                    layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 1)
                })
                listBox.addView(LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(10), dp(11), dp(8), dp(11))
                    isClickable = true
                    setOnClickListener {
                        dialog.dismiss()
                        onInsert(token)
                    }
                    addView(label(name, 14f, TEXT, true), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            }
        }
        render("")
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = render(s?.toString() ?: "")
        })
    }

    /** Images 3–4: Battery Level / Battery Temperature submenu with input box instead of slider. */
    private fun batteryMetricDialog(isTemp: Boolean, done: (String, String) -> Unit) {
        val labelTitle = if (isTemp) "Battery Temperature" else "Battery Level"
        val unit = if (isTemp) "°C" else "%"
        val maxVal = if (isTemp) 80 else 100
        val defaultVal = if (isTemp) 40 else 50

        val step1 = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val group1 = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        val rIncDec = glassRadioButton("Increase/Decrease", true)
        val rAny = glassRadioButton("Any Change", false)
        group1.addView(rIncDec)
        group1.addView(rAny)
        step1.addView(group1)

        showGlassContentDialog(
            title = labelTitle,
            content = step1,
            positiveText = "OK",
            onPositive = {
                if (rAny.isChecked) {
                    val json = org.json.JSONObject().put("mode", "any").toString()
                    done(json, "Any Change")
                    true
                } else {
                    val step2 = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                    val dirGroup = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
                    val rDec = glassRadioButton("Decreases to", true)
                    val rInc = glassRadioButton("Increases to", false)
                    dirGroup.addView(rDec)
                    dirGroup.addView(rInc)
                    val numBox = EditText(this).apply {
                        hint = "0 to $maxVal ($unit)"
                        setText(defaultVal.toString())
                        inputType = InputType.TYPE_CLASS_NUMBER
                        setTextColor(TEXT); setHintTextColor(SECONDARY)
                        background = glass(14, Glass.WELL)
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                    }
                    step2.addView(dirGroup, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(8) })
                    step2.addView(numBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
                    showGlassContentDialog(
                        title = "$labelTitle Trigger",
                        content = step2,
                        positiveText = "OK",
                        onPositive = {
                            val n = numBox.text.toString().trim().toIntOrNull()
                            if (n == null || n !in 0..maxVal) {
                                toast("Enter a number from 0 to $maxVal")
                                false
                            } else {
                                val mode = if (rInc.isChecked) "inc" else "dec"
                                val json = org.json.JSONObject()
                                    .put("mode", mode)
                                    .put("value", n)
                                    .toString()
                                val summary = "${if (mode == "inc") "Increases to" else "Decreases to"} $n$unit"
                                done(json, summary)
                                true
                            }
                        },
                        negativeText = "Cancel",
                        widthFraction = 0.74f,
                        forceFullWidth = false,
                    )
                    true
                }
            },
            negativeText = "Cancel",
            widthFraction = 0.68f,
            forceFullWidth = false,
        )
    }

    /** Image 5: Power Connected/Disconnected submenu. */
    private fun powerEventDialog(done: (String, String) -> Unit) {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val group = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        val rOn = glassRadioButton("Power Connected", true)
        val rOff = glassRadioButton("Power Disconnected", false)
        group.addView(rOn)
        group.addView(rOff)
        layout.addView(group)
        showGlassContentDialog(
            title = "Select Option",
            content = layout,
            positiveText = "OK",
            onPositive = {
                if (rOn.isChecked) done(Trigger.POWER_ON.name, "Power Connected")
                else done(Trigger.POWER_OFF.name, "Power Disconnected")
                true
            },
            negativeText = "Cancel",
            widthFraction = 0.68f,
            forceFullWidth = false,
        )
    }

    /** Builds the reusable "Applications: All applications  [⊞]" row. */
    private fun appSelectorRow(
        selectedLabel: android.widget.TextView,
        onTapPick: () -> Unit,
    ): LinearLayout = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, 0, 0, dp(8))
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(label("Applications", 12f, SECONDARY, true))
            addView(selectedLabel)
        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        addView(label("⊞", 20f, TEXT, true).apply {
            gravity = Gravity.CENTER
            background = glass(12, Glass.KEY, tone = itemTileTone)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            isClickable = true
            setOnClickListener { onTapPick() }
        })
    }

    /** Builds the reusable "Text to match  [...]" input row with Magic Text picker button. */
    private fun textWithMagicRow(textBox: EditText): LinearLayout = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(textBox, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = dp(8) })
        addView(label("...", 16f, TEXT, true).apply {
            gravity = Gravity.CENTER
            background = glass(12, Glass.KEY, tone = itemTileTone)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            isClickable = true
            setOnClickListener {
                showMagicTextPicker { token ->
                    val pos = textBox.selectionStart.coerceAtLeast(0)
                    textBox.text.insert(pos, token)
                }
            }
        })
    }

    /** Attaches live enable/disable control to OK button based on EditText being non-blank. */
    private fun bindOkToText(textBox: EditText, okBtn: android.widget.TextView?) {
        if (okBtn == null) return
        fun refresh() {
            val valid = textBox.text.toString().trim().isNotEmpty()
            okBtn.isEnabled = valid
            okBtn.isClickable = valid
            okBtn.alpha = if (valid) 1f else 0.35f
        }
        refresh()
        textBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = refresh()
        })
    }

    /** Image 3: Application Launched/Closed -> then opens async Select Applications popup. */
    private fun appLaunchedDialog(done: (String, String) -> Unit) {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val group = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        val rLaunched = glassRadioButton("Application Launched", true)
        val rClosed = glassRadioButton("Application Closed", false)
        group.addView(rLaunched)
        group.addView(rClosed)
        val cbLegacy = glassCheckBox("Force legacy mechanism", false)
        layout.addView(group)
        layout.addView(cbLegacy, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(6) })
        layout.addView(label(
            "Fallback option if you experience issues with app launch detection.",
            12f, SECONDARY
        ).apply { setPadding(dp(8), dp(2), dp(8), dp(4)) })

        showGlassContentDialog(
            title = "Select Option",
            content = layout,
            positiveText = "OK",
            onPositive = {
                val mode = if (rLaunched.isChecked) "launched" else "closed"
                val legacy = cbLegacy.isChecked
                showMultiAppPicker(emptySet()) { pkgs, labels ->
                    val json = org.json.JSONObject()
                        .put("mode", mode)
                        .put("legacy", legacy)
                        .put("apps", org.json.JSONArray(pkgs))
                        .toString()
                    val summary = "${if (mode == "launched") "Launched" else "Closed"} • ${appsSummary(labels)}"
                    done(json, summary)
                }
                true
            },
            negativeText = "Cancel",
            widthFraction = 0.78f,
            forceFullWidth = false,
        )
    }

    /** Images 4–5: Popup Message trigger dialog (Contains / Exact match above text, app picker, OK disabled when blank). */
    private fun popupMessageDialog(done: (String, String) -> Unit) {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        var selectedPkgs = emptyList<String>()
        var selectedLabels = emptyList<String>()
        val appLabel = label("All applications", 15f, TEXT, true)
        layout.addView(appSelectorRow(appLabel) {
            showMultiAppPicker(selectedPkgs.toSet()) { pkgs, labels ->
                selectedPkgs = pkgs; selectedLabels = labels
                appLabel.text = appsSummary(labels)
            }
        })

        val matchGroup = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        val rContains = glassRadioButton("Contains", true)
        val rExact = glassRadioButton("Exact match", false)
        matchGroup.addView(rContains); matchGroup.addView(rExact)
        layout.addView(matchGroup, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(6) })

        layout.addView(label("Text to match", 12f, CHOSEN, true))
        val textBox = EditText(this).apply {
            hint = "e.g. {battery} or message text"
            setTextColor(TEXT); setHintTextColor(SECONDARY)
            background = glass(14, Glass.WELL)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        layout.addView(textWithMagicRow(textBox), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(4) })
        layout.addView(label("* wildcards supported", 11f, SECONDARY).apply { setPadding(dp(4), dp(4), 0, dp(6)) })

        val cbRegex = glassCheckBox("Enable regular expression matching", false)
        val cbCase = glassCheckBox("Case insensitive", true)
        layout.addView(cbRegex)
        layout.addView(cbCase)

        showGlassContentDialog(
            title = "Popup Message",
            content = ScrollView(this).apply { addView(layout) },
            positiveText = "OK",
            onPositive = {
                val query = textBox.text.toString().trim()
                if (query.isEmpty()) return@showGlassContentDialog false
                val match = if (rExact.isChecked) "exact" else "contains"
                val json = org.json.JSONObject()
                    .put("match", match)
                    .put("regex", cbRegex.isChecked)
                    .put("ci", cbCase.isChecked)
                    .put("text", query)
                    .put("apps", org.json.JSONArray(selectedPkgs))
                    .toString()
                val summary = "${if (match == "exact") "Exact" else "Contains"}: $query • ${appsSummary(selectedLabels)}"
                done(json, summary)
                true
            },
            negativeText = "Cancel",
            widthFraction = 0.84f,
            forceFullWidth = false,
            onReady = { ok -> bindOkToText(textBox, ok) },
        )
    }

    /** Images 6–7: Screen Content trigger dialog with Exact match (replacing View id), Update Rate, and OK disabled when blank. */
    private fun screenContentDialog(done: (String, String) -> Unit) {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        var selectedPkgs = emptyList<String>()
        var selectedLabels = emptyList<String>()
        val appLabel = label("All applications", 15f, TEXT, true)
        layout.addView(appSelectorRow(appLabel) {
            showMultiAppPicker(selectedPkgs.toSet()) { pkgs, labels ->
                selectedPkgs = pkgs; selectedLabels = labels
                appLabel.text = appsSummary(labels)
            }
        })

        val stateGroup = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        val rOn = glassRadioButton("On Screen", true)
        val rOff = glassRadioButton("Off Screen", false)
        stateGroup.addView(rOn); stateGroup.addView(rOff)
        layout.addView(stateGroup, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(6) })

        layout.addView(label("Match Option", 12f, SECONDARY, true))
        val matchGroup = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        val rContains = glassRadioButton("Text content", true)
        val rExact = glassRadioButton("Exact match", false)
        matchGroup.addView(rContains); matchGroup.addView(rExact)
        layout.addView(matchGroup, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(6) })

        layout.addView(label("Text to match", 12f, CHOSEN, true))
        val textBox = EditText(this).apply {
            hint = "Text to match (* wildcards supported)"
            setTextColor(TEXT); setHintTextColor(SECONDARY)
            background = glass(14, Glass.WELL)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        layout.addView(textWithMagicRow(textBox), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(4) })
        layout.addView(label("* wildcards supported", 11f, SECONDARY).apply { setPadding(dp(4), dp(4), 0, dp(6)) })

        val cbRegex = glassCheckBox("Enable regular expression matching", false)
        val cbCase = glassCheckBox("Case insensitive", true)
        val cbOverlays = glassCheckBox("Include overlays", false)
        layout.addView(cbRegex)
        layout.addView(cbCase)
        layout.addView(cbOverlays)

        fun rateText(): String {
            val ms = Store.readScreenUpdateRateMs(this)
            return if (ms % 1000L == 0L) "${ms / 1000L}s" else "${ms / 1000.0}s"
        }
        val rateLink = label("Read Screen Update Rate (${rateText()})", 13f, CHOSEN, true).apply {
            setPadding(dp(6), dp(10), dp(6), dp(4))
            isClickable = true
        }
        rateLink.setOnClickListener {
            val rates = listOf(100L to "0.1", 250L to "0.25", 500L to "0.5", 1000L to "1",
                2000L to "2", 3000L to "3", 4000L to "4", 5000L to "5")
            val cur = Store.readScreenUpdateRateMs(this)
            showGlassPopup(
                "Update Rate (Seconds)",
                rates.map { (ms, lbl) ->
                    PopupEntry(if (ms == cur) "✓  $lbl" else lbl, color = if (ms == cur) CHOSEN else TEXT) {
                        Store.setReadScreenUpdateRateMs(this, ms)
                        rateLink.text = "Read Screen Update Rate (${rateText()})"
                    }
                }
            )
        }
        layout.addView(rateLink)

        showGlassContentDialog(
            title = "Screen Content",
            content = ScrollView(this).apply { addView(layout) },
            positiveText = "OK",
            onPositive = {
                val query = textBox.text.toString().trim()
                if (query.isEmpty()) return@showGlassContentDialog false
                val state = if (rOn.isChecked) "on" else "off"
                val match = if (rExact.isChecked) "exact" else "contains"
                val json = org.json.JSONObject()
                    .put("state", state)
                    .put("match", match)
                    .put("regex", cbRegex.isChecked)
                    .put("ci", cbCase.isChecked)
                    .put("overlays", cbOverlays.isChecked)
                    .put("text", query)
                    .put("apps", org.json.JSONArray(selectedPkgs))
                    .toString()
                val summary = "${if (state == "on") "On" else "Off"} Screen • ${if (match == "exact") "Exact" else "Text"}: $query"
                done(json, summary)
                true
            },
            negativeText = "Cancel",
            widthFraction = 0.84f,
            forceFullWidth = false,
            onReady = { ok -> bindOkToText(textBox, ok) },
        )
    }

    /** Image 8: UI Click trigger dialog (Click / Long click, app picker, content desc option, OK disabled when blank). */
    private fun uiClickDialog(done: (String, String) -> Unit) {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        var selectedPkgs = emptyList<String>()
        var selectedLabels = emptyList<String>()
        val appLabel = label("All applications", 15f, TEXT, true)
        layout.addView(appSelectorRow(appLabel) {
            showMultiAppPicker(selectedPkgs.toSet()) { pkgs, labels ->
                selectedPkgs = pkgs; selectedLabels = labels
                appLabel.text = appsSummary(labels)
            }
        })

        val clickGroup = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        val rClick = glassRadioButton("Click", true)
        val rLong = glassRadioButton("Long click", false)
        clickGroup.addView(rClick); clickGroup.addView(rLong)
        layout.addView(clickGroup, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(6) })

        layout.addView(label("Text to match", 12f, CHOSEN, true))
        val textBox = EditText(this).apply {
            hint = "Button or item text (* wildcards)"
            setTextColor(TEXT); setHintTextColor(SECONDARY)
            background = glass(14, Glass.WELL)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        layout.addView(textWithMagicRow(textBox), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(4) })
        layout.addView(label("* wildcards supported", 11f, SECONDARY).apply { setPadding(dp(4), dp(4), 0, dp(6)) })

        val cbRegex = glassCheckBox("Enable regular expression matching", false)
        val cbCase = glassCheckBox("Case insensitive", true)
        val cbDesc = glassCheckBox("Match content description text (eg. for images)", true)
        layout.addView(cbRegex)
        layout.addView(cbCase)
        layout.addView(cbDesc)

        showGlassContentDialog(
            title = "UI Click",
            content = ScrollView(this).apply { addView(layout) },
            positiveText = "OK",
            onPositive = {
                val query = textBox.text.toString().trim()
                if (query.isEmpty()) return@showGlassContentDialog false
                val clickType = if (rLong.isChecked) "long" else "click"
                val json = org.json.JSONObject()
                    .put("clickType", clickType)
                    .put("regex", cbRegex.isChecked)
                    .put("ci", cbCase.isChecked)
                    .put("desc", cbDesc.isChecked)
                    .put("text", query)
                    .put("apps", org.json.JSONArray(selectedPkgs))
                    .toString()
                val summary = "${if (clickType == "long") "Long click" else "Click"}: $query • ${appsSummary(selectedLabels)}"
                done(json, summary)
                true
            },
            negativeText = "Cancel",
            widthFraction = 0.84f,
            forceFullWidth = false,
            onReady = { ok -> bindOkToText(textBox, ok) },
        )
    }

    /** Clean Title + Message dialog for Display Dialog action. */
    private fun displayDialogConfig(done: (String, String) -> Unit) {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val titleBox = EditText(this).apply {
            hint = "Dialog title (optional)"
            setTextColor(TEXT); setHintTextColor(SECONDARY)
            background = glass(14, Glass.WELL)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val msgBox = EditText(this).apply {
            hint = "Message (use {varName} for variables)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 3
            gravity = Gravity.TOP or Gravity.START
            setTextColor(TEXT); setHintTextColor(SECONDARY)
            background = glass(14, Glass.WELL)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        layout.addView(titleBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(8) })
        layout.addView(msgBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        showGlassContentDialog(
            title = "Display Dialog",
            content = layout,
            positiveText = "OK",
            onPositive = {
                val t = titleBox.text.toString().trim()
                val m = msgBox.text.toString().trim()
                if (m.isEmpty()) {
                    toast("Enter a message")
                    false
                } else {
                    val value = if (t.isNotEmpty()) "$t||$m" else m
                    val summary = if (t.isNotEmpty()) "$t: $m" else m
                    done(value, summary)
                    true
                }
            },
            negativeText = "Cancel",
            widthFraction = 0.78f,
            forceFullWidth = false,
        )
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
                glassCheckBox(d, true).apply { tag = idx + 1 }.also { layout.addView(it) }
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
        val rSec = glassRadioButton("Sec", true)
        val rMin = glassRadioButton("Min", false)
        val rHr = glassRadioButton("Hr", false)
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
        val container = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val loadingBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(24), dp(12), dp(24))
            addView(android.widget.ProgressBar(this@EditActivity).apply {
                isIndeterminate = true
            }, LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginEnd = dp(12) })
            addView(label("Loading apps...", 15f, TEXT, true))
        }
        container.addView(loadingBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        val dialog = showGlassContentDialog(
            title = "Choose an app",
            content = container,
            negativeText = "Cancel",
            widthFraction = 0.78f,
            forceFullWidth = false,
        )
        Thread {
            val loaded = packageManager.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
            ).map {
                val pkg = it.activityInfo.packageName
                val label = it.loadLabel(packageManager).toString()
                val icon = try { it.loadIcon(packageManager) } catch (_: Exception) { null }
                Triple(pkg, label, icon)
            }.distinctBy { it.first }
                .sortedBy { it.second.lowercase() }
            runOnUiThread {
                if (!dialog.isShowing) return@runOnUiThread
                container.removeAllViews()
                val search = EditText(this).apply {
                    hint = "Search apps..."
                    setTextColor(TEXT); setHintTextColor(SECONDARY)
                    background = glass(14, Glass.WELL)
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                }
                val listBox = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(0, 0, dp(10), 0)
                }
                val sv = ScrollView(this).apply {
                    scrollBarStyle = View.SCROLLBARS_OUTSIDE_OVERLAY
                    addView(listBox)
                }
                fun render(q: String) {
                    listBox.removeAllViews()
                    val query = q.trim().lowercase()
                    val filtered = if (query.isEmpty()) loaded else loaded.filter {
                        it.second.lowercase().contains(query) || it.first.lowercase().contains(query)
                    }
                    filtered.forEachIndexed { idx, (pkg, lbl, appIcon) ->
                        if (idx > 0) listBox.addView(View(this).apply {
                            setBackgroundColor(DIVIDER)
                            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 1)
                        })
                        listBox.addView(LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            setPadding(dp(8), dp(10), dp(8), dp(10))
                            isClickable = true
                            setOnClickListener {
                                dialog.dismiss()
                                done(pkg, lbl)
                            }
                            addView(android.widget.ImageView(this@EditActivity).apply {
                                setImageDrawable(appIcon)
                                scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                            }, LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginEnd = dp(10) })
                            addView(label(lbl, 15f, TEXT, true), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
                    }
                }
                search.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                    override fun afterTextChanged(s: Editable?) = render(s?.toString() ?: "")
                })
                container.addView(search, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(6) })
                container.addView(sv, LinearLayout.LayoutParams(MATCH_PARENT, dp(360)))
                render("")
            }
        }.start()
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
