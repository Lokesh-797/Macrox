package com.lokesh.macrox

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import kotlin.math.roundToInt

const val BACKGROUND = 0xFF02060C.toInt()
const val ACCENT = 0xFF3A82F7.toInt()
const val TEXT = 0xFFF5F5F7.toInt()
const val SECONDARY = 0xFFA2A2AB.toInt()
const val CHOSEN = 0xFF5EB8FF.toInt()
const val DANGER = 0xFFFF6B6B.toInt()
const val SUCCESS = 0xFF7AD68B.toInt()
const val DIVIDER = 0x24FFFFFF

/** One row inside a glass popup menu (centered or anchored right-side). */
data class PopupEntry(
    val title: String,
    val enabled: Boolean = true,
    val color: Int = TEXT,
    val action: () -> Unit,
)

/** The same dark glass screens as Cross Clipboard. */
abstract class Screen : Activity() {
    protected lateinit var list: LinearLayout
    protected lateinit var scroll: ScrollView
    private lateinit var bodyFrame: FrameLayout
    private lateinit var root: LinearLayout
    private var bar: View? = null
    private var fab: View? = null
    private var lastImeVisible = false

    fun dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.setBackgroundColor(BACKGROUND)
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(84))
        }
        scroll = ScrollView(this).apply { isFillViewport = true; addView(list) }
        bodyFrame = FrameLayout(this).apply {
            addView(scroll, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF0B1524.toInt(), 0xFF02060C.toInt(), 0xFF081120.toInt()))
            setOnApplyWindowInsetsListener { v, insets ->
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    val bars = insets.getInsets(
                        android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout()
                    )
                    val ime = insets.getInsets(android.view.WindowInsets.Type.ime())
                    val imeVisible = ime.bottom > bars.bottom
                    if (lastImeVisible && !imeVisible) {
                        v.post { onKeyboardHidden() }
                    }
                    lastImeVisible = imeVisible
                    v.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
                } else {
                    @Suppress("DEPRECATION")
                    v.setPadding(
                        insets.systemWindowInsetLeft,
                        insets.systemWindowInsetTop,
                        insets.systemWindowInsetRight,
                        insets.systemWindowInsetBottom
                    )
                }
                insets
            }
            addView(bodyFrame, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        }
        setContentView(root)
    }

    protected abstract fun content()

    /** Called when the soft keyboard closes (API 30+). */
    protected open fun onKeyboardHidden() = Unit

    /** The bar under the list; null for screens without tabs. */
    protected open fun bottomBar(): View? = null

    /** Optional fixed small-tile floating button pinned at bottom-right above bottomBar. */
    protected open fun floatingButton(): View? = null

    protected fun rebuild() {
        val position = scroll.scrollY
        list.removeAllViews()
        content()
        fab?.let { bodyFrame.removeView(it) }
        fab = floatingButton()?.also {
            bodyFrame.addView(it, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                gravity = Gravity.BOTTOM or Gravity.END
                rightMargin = dp(16)
                bottomMargin = dp(14)
            })
        }
        bar?.let { root.removeView(it) }
        bar = bottomBar()?.also {
            val barW = (resources.displayMetrics.widthPixels * 0.65f).roundToInt()
            root.addView(it, LinearLayout.LayoutParams(barW, WRAP_CONTENT).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(3)
                bottomMargin = dp(8)
            })
        }
        scroll.post { scroll.scrollTo(0, position) }
    }

    fun glass(radius: Int, kind: Int = Glass.KEY, lit: Boolean = false, tone: IntArray? = null) =
        Glass(resources.displayMetrics.density, radius.toFloat(), kind, tone = tone).also { it.lit = lit }

    fun label(text: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        this.text = text; textSize = size; setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    fun icon(res: Int, tint: Int, size: Int) = ImageView(this).apply {
        setImageResource(res)
        imageTintList = ColorStateList.valueOf(tint)
        layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
    }

    fun LinearLayout.addSpaced(view: View, top: Int) =
        addView(view, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(top) })

    protected fun header(title: String, back: Boolean = false) = list.addView(LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(4), dp(10), 0, dp(8))
        if (back) addView(label("‹", 34f, TEXT).apply { setPadding(0, 0, dp(16), dp(4)); setOnClickListener { finish() } })
        addView(label(title, 26f, TEXT, true))
    })

    protected fun card(title: String? = null, build: LinearLayout.() -> Unit) {
        if (title != null) list.addSpaced(label(title, 14f, ACCENT).apply { setPadding(dp(8), 0, 0, 0) }, 16)
        list.addSpaced(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glass(22, Glass.PANEL)
            setPadding(dp(14), dp(10), dp(14), dp(14))
            build()
        }, if (title != null) 6 else 12)
    }

    fun LinearLayout.note(text: String) = label(text, 13f, SECONDARY).also { addSpaced(it, 6) }

    fun button(text: String, primary: Boolean = false, color: Int = TEXT, action: () -> Unit) =
        label(text, 15f, color, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = glass(24, lit = primary)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }

    /** Small floating tile button pinned to bottom-right of a screen. */
    fun smallFloatingTile(text: String, primary: Boolean = true, action: () -> Unit) =
        label(text, 14f, TEXT, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(11), dp(18), dp(11))
            background = glass(18, lit = primary)
            elevation = dp(8).toFloat()
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }

    /** A row with a title, a line below it and something at its end. */
    fun LinearLayout.entry(title: String, summary: String, end: View? = null, action: () -> Unit) = addSpaced(LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(14), dp(10), dp(12), dp(10))
        background = glass(18)
        isClickable = true
        setOnClickListener { action() }
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(label(title, 17f, TEXT))
            if (summary.isNotEmpty()) addView(label(summary, 13f, SECONDARY))
        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        addView(end ?: label("›", 26f, SECONDARY))
    }, 6)

    fun switch(checked: Boolean, changed: (Boolean) -> Unit) = Switch(this).apply {
        isChecked = checked
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        thumbTintList = ColorStateList(states, intArrayOf(Color.WHITE, 0xFFD0D0D4.toInt()))
        trackTintList = ColorStateList(states, intArrayOf(ACCENT, 0xFF6A6A72.toInt()))
        trackTintMode = android.graphics.PorterDuff.Mode.SRC_IN
        setOnCheckedChangeListener { _, on -> changed(on) }
    }

    fun glassCheckBox(text: String, checked: Boolean = true) = android.widget.CheckBox(this).apply {
        this.text = text
        isChecked = checked
        setTextColor(TEXT)
        setPadding(dp(6), dp(8), dp(8), dp(8))
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        buttonTintList = ColorStateList(states, intArrayOf(CHOSEN, SECONDARY))
    }

    fun glassRadioButton(text: String, checked: Boolean = false) = android.widget.RadioButton(this).apply {
        this.text = text
        isChecked = checked
        setTextColor(TEXT)
        id = View.generateViewId()
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        buttonTintList = ColorStateList(states, intArrayOf(CHOSEN, SECONDARY))
    }

    /** Computes exact tight width from longest header/entry text using TextPaint (never bloated by MATCH_PARENT). */
    private fun measureTextPopupWidth(
        title: String?,
        entries: List<PopupEntry>,
        titleSp: Float,
        itemSp: Float,
        hPadDp: Int,
        minDp: Int = 128,
        maxFraction: Float = 0.88f,
    ): Int {
        val density = resources.displayMetrics.density
        val scaled = resources.displayMetrics.scaledDensity
        val paint = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD
        }
        var maxTextPx = 0f
        if (!title.isNullOrBlank()) {
            paint.textSize = titleSp * scaled
            maxTextPx = maxOf(maxTextPx, paint.measureText(title))
        }
        paint.textSize = itemSp * scaled
        entries.forEach { e ->
            maxTextPx = maxOf(maxTextPx, paint.measureText(e.title))
        }
        val desired = (maxTextPx + hPadDp * density).roundToInt()
        val maxW = (resources.displayMetrics.widthPixels * maxFraction).roundToInt()
        return desired.coerceIn(dp(minDp), maxW)
    }

    /** Measures natural width of a custom content dialog panel. */
    private fun measurePopupWidth(panel: View, minDp: Int = 168, maxFraction: Float = 0.92f): Int {
        val screenW = resources.displayMetrics.widthPixels
        val minW = dp(minDp)
        val maxW = (screenW * maxFraction).roundToInt()
        panel.measure(
            View.MeasureSpec.makeMeasureSpec(maxW, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        return panel.measuredWidth.coerceIn(minW, maxW)
    }

    private fun dividerView() = View(this).apply {
        setBackgroundColor(DIVIDER)
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 1.coerceAtLeast(dp(1) / 2))
    }

    /** Image 1 style centered glass popup list (tight width hugging longest header/option). */
    fun showGlassPopup(title: String? = null, entries: List<PopupEntry>, onDismiss: (() -> Unit)? = null): Dialog {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glass(24, Glass.PANEL)
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        if (!title.isNullOrBlank()) {
            panel.addView(label(title, 17f, CHOSEN, true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(14), dp(10), dp(14), dp(12))
            }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            panel.addView(dividerView())
        }
        val listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        entries.forEachIndexed { idx, entry ->
            if (idx > 0) listBox.addView(dividerView())
            listBox.addView(label(entry.title, 15f, entry.color, true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(12), dp(16), dp(12))
                alpha = if (entry.enabled) 1f else 0.35f
                isClickable = entry.enabled
                isEnabled = entry.enabled
                if (entry.enabled) {
                    setOnClickListener {
                        dialog.dismiss()
                        entry.action()
                    }
                }
            }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        if (entries.size > 8) {
            val sv = ScrollView(this).apply { addView(listBox) }
            panel.addView(sv, LinearLayout.LayoutParams(MATCH_PARENT, dp(400)))
        } else {
            panel.addView(listBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        dialog.setContentView(panel)
        val w = measureTextPopupWidth(title, entries, titleSp = 17f, itemSp = 15f, hPadDp = 56, minDp = 148, maxFraction = 0.88f)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.65f)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setLayout(w, WRAP_CONTENT)
            setGravity(Gravity.CENTER)
        }
        onDismiss?.let { dialog.setOnDismissListener { it() } }
        dialog.show()
        return dialog
    }

    /** Image 1 style right-side popup menu anchored cleanly to a 3-dot button, tight width hugging longest option. */
    fun showAnchoredGlassMenu(anchor: View, entries: List<PopupEntry>, title: String? = null) {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glass(20, Glass.PANEL)
            elevation = dp(12).toFloat()
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        val w = measureTextPopupWidth(title, entries, titleSp = 15f, itemSp = 14f, hPadDp = 46, minDp = 128, maxFraction = 0.78f)
        val popup = PopupWindow(panel, w, WRAP_CONTENT, true).apply {
            isOutsideTouchable = true
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            elevation = dp(12).toFloat()
        }
        if (!title.isNullOrBlank()) {
            panel.addView(label(title, 15f, CHOSEN, true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(8), dp(12), dp(10))
            }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            panel.addView(dividerView())
        }
        entries.forEachIndexed { idx, entry ->
            if (idx > 0) panel.addView(dividerView())
            panel.addView(label(entry.title, 14f, entry.color, true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(14), dp(11), dp(14), dp(11))
                alpha = if (entry.enabled) 1f else 0.35f
                isClickable = entry.enabled
                isEnabled = entry.enabled
                if (entry.enabled) {
                    setOnClickListener {
                        popup.dismiss()
                        entry.action()
                    }
                }
            }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        val xOff = anchor.width - w
        popup.showAsDropDown(anchor, xOff, dp(4))
    }

    /** Image 1 style centered glass modal dialog, auto-sized cleanly when content is narrower than maxFraction. */
    fun showGlassContentDialog(
        title: String,
        content: View,
        positiveText: String? = null,
        onPositive: ((Dialog) -> Boolean)? = null,
        negativeText: String? = "Close",
        neutralText: String? = null,
        onNeutral: ((Dialog) -> Unit)? = null,
        widthFraction: Float = 0.90f,
        forceFullWidth: Boolean = false,
        onReady: ((TextView?) -> Unit)? = null,
    ): Dialog {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glass(24, Glass.PANEL)
            setPadding(dp(14), dp(10), dp(14), dp(12))
        }
        panel.addView(label(title, 17f, CHOSEN, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(6), dp(12), dp(10))
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        panel.addView(dividerView())
        panel.addView(content, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            topMargin = dp(8)
        })
        var positiveBtn: TextView? = null
        if (positiveText != null || negativeText != null || neutralText != null) {
            panel.addView(dividerView().apply {
                (layoutParams as LinearLayout.LayoutParams).topMargin = dp(10)
            })
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(0, dp(6), 0, 0)
            }
            if (neutralText != null) {
                row.addView(label(neutralText, 14f, DANGER, true).apply {
                    gravity = Gravity.CENTER
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    isClickable = true
                    setOnClickListener {
                        dialog.dismiss()
                        onNeutral?.invoke(dialog)
                    }
                }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            }
            if (negativeText != null) {
                row.addView(label(negativeText, 14f, SECONDARY, true).apply {
                    gravity = Gravity.CENTER
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    isClickable = true
                    setOnClickListener { dialog.dismiss() }
                }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            }
            if (positiveText != null) {
                positiveBtn = label(positiveText, 14f, CHOSEN, true).apply {
                    gravity = Gravity.CENTER
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    isClickable = true
                    setOnClickListener {
                        if (!isEnabled) return@setOnClickListener
                        val shouldClose = onPositive?.invoke(dialog) ?: true
                        if (shouldClose) dialog.dismiss()
                    }
                }
                row.addView(positiveBtn, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            }
            panel.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        onReady?.invoke(positiveBtn)
        dialog.setContentView(panel)
        val w = if (forceFullWidth) (resources.displayMetrics.widthPixels * widthFraction).roundToInt()
        else measurePopupWidth(panel, minDp = 220, maxFraction = widthFraction)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.65f)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setLayout(w, WRAP_CONTENT)
            setGravity(Gravity.CENTER)
        }
        dialog.show()
        return dialog
    }

    /** Image 1 style confirmation popup. */
    fun showGlassConfirm(title: String, message: String, confirmText: String, confirmColor: Int = DANGER, onConfirm: () -> Unit) {
        val msgView = label(message, 14f, TEXT).apply {
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(10), dp(8), dp(10))
        }
        showGlassContentDialog(
            title = title,
            content = msgView,
            positiveText = confirmText,
            onPositive = { onConfirm(); true },
            negativeText = "Cancel",
            widthFraction = 0.78f,
        )
    }

    /** Reusable Image 1 style Category picker with "+ Add new". */
    fun showCategoryPicker(current: String, onPicked: (String) -> Unit) {
        val cats = Store.categories(this)
        val entries = mutableListOf<PopupEntry>()
        entries.add(PopupEntry("+ Add new", color = CHOSEN) {
            val box = EditText(this).apply {
                hint = "New category name"
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
                setTextColor(TEXT)
                setHintTextColor(SECONDARY)
                background = glass(14, Glass.WELL)
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            showGlassContentDialog(
                title = "New Category",
                content = box,
                positiveText = "Add",
                onPositive = {
                    val created = Store.addCategory(this, box.text.toString())
                    if (created != null) {
                        onPicked(created)
                        true
                    } else false
                },
                negativeText = "Cancel",
                widthFraction = 0.78f,
            )
        })
        cats.forEach { cat ->
            val labelText = if (cat == current) "✓  $cat" else cat
            entries.add(PopupEntry(labelText, color = if (cat == current) CHOSEN else TEXT) {
                onPicked(cat)
            })
        }
        showGlassPopup("Select Category", entries)
    }

    fun AlertDialog.Builder.showGlass(): AlertDialog = show().also { dialog ->
        dialog.window?.setBackgroundDrawable(InsetDrawable(glass(26, Glass.PANEL), dp(14)))
        listOf(AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE).mapNotNull { dialog.getButton(it) }
            .forEach { it.setTextColor(CHOSEN); it.isAllCaps = false }
    }
}
