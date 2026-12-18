package com.kuki.agent.control

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

object OverlayPill {
    private var view: LinearLayout? = null
    private var wm: WindowManager? = null

    fun canShow(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun show(context: Context, assistantName: String, onStop: () -> Unit) {
        if (!canShow(context) || view != null) return
        val ctx = context.applicationContext
        val density = ctx.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(10), dp(10), dp(10))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(28).toFloat()
                setColor(0xE61D1D1F.toInt())
            }
            elevation = dp(8).toFloat()
        }
        val label = TextView(ctx).apply {
            text = "● $assistantName is working"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 15f
        }
        val stop = Button(ctx).apply {
            text = "Stop"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 15f
            isAllCaps = false
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(0xFF0071E3.toInt())
            }
            setPadding(dp(20), dp(6), dp(20), dp(6))
            setOnClickListener { onStop() }
        }
        layout.addView(label)
        layout.addView(stop, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { leftMargin = dp(14) })

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(72)
        }
        // Draggable
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0
        layout.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY; startX = params.x; startY = params.y; true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (e.rawX - downX).toInt()
                    params.y = startY + (e.rawY - downY).toInt()
                    try { wm?.updateViewLayout(v, params) } catch (ex: Exception) {}
                    true
                }
                else -> false
            }
        }
        try {
            wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm?.addView(layout, params)
            view = layout
        } catch (e: Exception) {
            view = null
        }
    }

    fun hide() {
        try { view?.let { wm?.removeView(it) } } catch (e: Exception) {}
        view = null
    }
}
