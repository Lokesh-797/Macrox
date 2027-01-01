package com.lokesh.macrox

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import kotlin.math.roundToInt

/** Lightweight translucent dark-glass dialog shown by the 'Display Dialog' action. */
class DialogActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val title = intent.getStringExtra("title").orEmpty().ifBlank { "Macrox" }
        val message = intent.getStringExtra("message").orEmpty()
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).roundToInt()

        window.setBackgroundDrawable(ColorDrawable(0xAA000000.toInt()))
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.setDimAmount(0.55f)

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Glass(d, 24f, Glass.PANEL)
            setPadding(dp(18), dp(14), dp(18), dp(12))
            addView(TextView(this@DialogActivity).apply {
                text = title
                textSize = 18f
                setTextColor(CHOSEN)
                setTypeface(typeface, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(4), dp(8), dp(10))
            })
            addView(android.view.View(this@DialogActivity).apply {
                setBackgroundColor(DIVIDER)
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1))
            addView(TextView(this@DialogActivity).apply {
                text = message.ifBlank { "(No message)" }
                textSize = 15f
                setTextColor(TEXT)
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(16), dp(8), dp(16))
            })
            addView(android.view.View(this@DialogActivity).apply {
                setBackgroundColor(DIVIDER)
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1))
            addView(TextView(this@DialogActivity).apply {
                text = "OK"
                textSize = 15f
                setTextColor(CHOSEN)
                setTypeface(typeface, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(12), dp(12), dp(8))
                isClickable = true
                setOnClickListener { finish() }
            })
        }

        val root = FrameLayout(this).apply {
            setOnClickListener { finish() }
            addView(panel, FrameLayout.LayoutParams(
                (resources.displayMetrics.widthPixels * 0.84f).roundToInt(),
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply { gravity = Gravity.CENTER })
        }
        setContentView(root)
    }
}
