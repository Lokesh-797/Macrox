package com.lokesh.macrox

import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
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

/** The same dark glass screens as Cross Clipboard. */
abstract class Screen : Activity() {
    protected lateinit var list: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var root: LinearLayout
    private var bar: View? = null

    fun dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.setBackgroundColor(BACKGROUND)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), dp(24)) }
        scroll = ScrollView(this).apply { isFillViewport = true; addView(list) }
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
            addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        }
        setContentView(root)
    }

    protected abstract fun content()

    /** The bar under the list; null for screens without tabs. */
    protected open fun bottomBar(): View? = null

    protected fun rebuild() {
        val position = scroll.scrollY
        list.removeAllViews()
        content()
        bar?.let { root.removeView(it) }
        bar = bottomBar()?.also {
            root.addView(it, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                setMargins(dp(12), dp(6), dp(12), dp(10))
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

    fun AlertDialog.Builder.showGlass(): AlertDialog = show().also { dialog ->
        dialog.window?.setBackgroundDrawable(InsetDrawable(glass(26, Glass.PANEL), dp(14)))
        listOf(AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE).mapNotNull { dialog.getButton(it) }
            .forEach { it.setTextColor(CHOSEN); it.isAllCaps = false }
    }
}
