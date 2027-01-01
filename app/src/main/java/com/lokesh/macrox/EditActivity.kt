package com.lokesh.macrox

import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.Toast

/** Name, triggers, conditions and actions of one macro. Saved only with the Save button. */
class EditActivity : Screen() {
    private lateinit var macro: Macro
    private lateinit var name: EditText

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

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        macro.name = name.text.toString()
        outState.putString("macro", macro.json().toString())
    }

    private val saved get() = Store.load(this).any { it.id == macro.id }

    override fun content() {
        header(if (saved) "Edit macro" else "New macro", back = true)
        (name.parent as? android.view.ViewGroup)?.removeView(name)
        list.addSpaced(name, 8)
        section("Triggers (when any happens)", "Add trigger", macro.triggers,
            Trigger.values().map { Choice(it.name, it.title, it.input) })
        section("Conditions (all must be true)", "Add condition", macro.conditions,
            Condition.values().map { Choice(it.name, it.title, it.input) })
        section("Actions (done in this order)", "Add action", macro.actions,
            Action.values().map { Choice(it.name, it.title, it.input) })
        list.addSpaced(button("Save", primary = true) { save() }, 20)
        if (macro.actions.isNotEmpty()) list.addSpaced(button("Test actions now") { Engine.run(this, named(), false) }, 8)
        if (saved) list.addSpaced(button("Delete macro", color = DANGER) {
            AlertDialog.Builder(this).setMessage("Delete this macro?")
                .setPositiveButton("Delete") { _, _ ->
                    Store.delete(this, macro.id)
                    MacroService.schedule(this)
                    finish()
                }
                .setNegativeButton("Cancel", null).showGlass()
        }, 8)
    }

    private class Choice(val type: String, val title: String, val input: Input)

    private fun section(title: String, add: String, items: MutableList<Item>, choices: List<Choice>) = card(title) {
        items.forEachIndexed { index, item ->
            entry(describe(item, choices.firstOrNull { it.type == item.type }?.title), "",
                label("✕", 18f, SECONDARY).apply {
                    setPadding(dp(12), dp(4), dp(4), dp(4))
                    setOnClickListener { items.removeAt(index); rebuild() }
                }) {}
        }
        addSpaced(button("+  $add") {
            AlertDialog.Builder(this@EditActivity).setTitle(add)
                .setItems(choices.map { it.title }.toTypedArray()) { _, i ->
                    ask(choices[i]) { value, label -> items.add(Item(choices[i].type, value, label)); rebuild() }
                }.showGlass()
        }, 8)
    }

    private fun ask(choice: Choice, done: (String, String) -> Unit) {
        when (choice.input) {
            Input.NONE -> done("", "")
            Input.TIME -> time(choice.title) { done(it, "") }
            Input.TIME_RANGE -> time("From") { from -> time("To") { to -> done("$from-$to", "") } }
            Input.PERCENT -> number(choice.title, "0 to 100", 0..100) { done(it, "") }
            Input.SECONDS -> number(choice.title, "Seconds", 1..3600) { done(it, "") }
            Input.TEXT -> text(choice.title, "", InputType.TYPE_CLASS_TEXT) { done(it, "") }
            Input.APP -> app(done)
        }
    }

    private fun time(title: String, done: (String) -> Unit) = TimePickerDialog(this,
        { _, h, m -> done("%02d:%02d".format(java.util.Locale.US, h, m)) }, 8, 0, true)
        .apply { setTitle(title) }.show()

    private fun text(title: String, hint: String, type: Int, done: (String) -> Unit) {
        val box = EditText(this).apply { this.hint = hint; inputType = type }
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
