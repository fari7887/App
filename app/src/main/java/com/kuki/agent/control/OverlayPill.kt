package com.kuki.agent.control

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.sin

/**
 * Dynamic Island-style state capsule (behavior inspired by Capsular, Apache-2.0;
 * original implementation). Compact pill at top-center showing Aiko's REAL state
 * with a live waveform; tap expands to reveal Stop. Removed when idle/stopped.
 * Animation runs only while the capsule is visible.
 */
enum class CapsuleState { LISTENING, THINKING, ACTING, SPEAKING, CONFIRMING }

object OverlayPill {
    private var root: LinearLayout? = null
    private var wm: WindowManager? = null
    private var label: TextView? = null
    private var stopBtn: Button? = null
    private var wave: WaveView? = null
    private var expanded = false
    @Volatile var level: Float = 0f

    fun canShow(context: Context): Boolean = Settings.canDrawOverlays(context)

    /** Back-compat entry (acting). */
    fun show(context: Context, assistantName: String, onStop: () -> Unit) =
        showState(context, assistantName, CapsuleState.ACTING, onStop)

    fun showState(context: Context, assistantName: String, state: CapsuleState,
                  onStop: () -> Unit) {
        if (!canShow(context)) return
        if (root == null) build(context, assistantName, onStop)
        update(assistantName, state)
    }

    fun update(assistantName: String, state: CapsuleState) {
        val l = label ?: return
        l.text = when (state) {
            CapsuleState.LISTENING -> "● Listening"
            CapsuleState.THINKING -> "● $assistantName is thinking"
            CapsuleState.ACTING -> "● $assistantName is working"
            CapsuleState.SPEAKING -> "● $assistantName is speaking"
            CapsuleState.CONFIRMING -> "● Confirm in $assistantName"
        }
        wave?.state = state
        wave?.invalidate()
    }

    private fun build(context: Context, assistantName: String, onStop: () -> Unit) {
        val ctx = context.applicationContext
        val density = ctx.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        expanded = false

        val waveView = WaveView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(54), dp(26))
        }
        wave = waveView
        val labelView = TextView(ctx).apply {
            text = "● $assistantName"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 14f
            setPadding(dp(4), 0, dp(6), 0)
        }
        label = labelView
        val stop = Button(ctx).apply {
            text = "Stop"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 14f
            isAllCaps = false
            visibility = View.GONE
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(0xFFFF453A.toInt())
            }
            setPadding(dp(18), dp(4), dp(18), dp(4))
            setOnClickListener { onStop() }
        }
        stopBtn = stop

        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(9), dp(12), dp(9))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(30).toFloat()
                setColor(0xF20A0A10.toInt())
                setStroke(dp(1), 0x33FFFFFF)
            }
            elevation = dp(10).toFloat()
            addView(waveView)
            addView(labelView)
            addView(stop, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = dp(10) })
        }
        root = layout

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(14)
        }
        // Tap = expand/collapse (springy scale), drag = move.
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
        layout.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY
                    startX = params.x; startY = params.y; moved = false; true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (kotlin.math.abs(dx) + kotlin.math.abs(dy) > dp(8)) moved = true
                    if (moved) {
                        params.x = startX + dx.toInt()
                        params.y = startY + dy.toInt()
                        try { wm?.updateViewLayout(v, params) } catch (ex: Exception) {}
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        expanded = !expanded
                        stop.visibility = if (expanded) View.VISIBLE else View.GONE
                        ValueAnimator.ofFloat(0.94f, 1f).apply {
                            duration = 260
                            interpolator = DecelerateInterpolator()
                            addUpdateListener {
                                val s = it.animatedValue as Float
                                v.scaleX = s; v.scaleY = s
                            }
                            start()
                        }
                    }
                    true
                }
                else -> false
            }
        }
        try {
            wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm?.addView(layout, params)
            waveView.start()
        } catch (e: Exception) {
            root = null; wave = null; label = null; stopBtn = null
        }
    }

    fun hide() {
        wave?.stop()
        try { root?.let { wm?.removeView(it) } } catch (e: Exception) {}
        root = null; wave = null; label = null; stopBtn = null; expanded = false
    }

    /** Live bars: listening = real RMS level, speaking/thinking = state pulse. */
    class WaveView(context: Context) : View(context) {
        var state: CapsuleState = CapsuleState.ACTING
        private var phase = 0f
        private var running = false
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF22D3EE.toInt()
            strokeCap = Paint.Cap.ROUND
        }
        private val tick = object : Runnable {
            override fun run() {
                if (!running) return
                phase += 0.35f
                invalidate()
                postDelayed(this, 50) // 20fps, only while visible
            }
        }
        fun start() { if (!running) { running = true; post(tick) } }
        fun stop() { running = false; removeCallbacks(tick) }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val bars = 5
            val w = width.toFloat(); val h = height.toFloat()
            val step = w / bars
            paint.strokeWidth = step * 0.42f
            val amp = when (state) {
                CapsuleState.LISTENING ->
                    ((level + 2f) / 12f).coerceIn(0.08f, 1f)
                CapsuleState.SPEAKING -> 0.55f
                CapsuleState.THINKING -> 0.30f
                CapsuleState.CONFIRMING -> 0.18f
                CapsuleState.ACTING -> 0.45f
            }
            paint.color = when (state) {
                CapsuleState.LISTENING -> 0xFF30D158.toInt()
                CapsuleState.SPEAKING -> 0xFFF472B6.toInt()
                CapsuleState.CONFIRMING -> 0xFFFF9F0A.toInt()
                else -> 0xFF22D3EE.toInt()
            }
            for (i in 0 until bars) {
                val waveAmp = amp * (0.45f + 0.55f *
                    kotlin.math.abs(sin(phase + i * 1.1f)))
                val barH = (h * waveAmp).coerceAtLeast(h * 0.12f)
                val x = step * i + step / 2f
                canvas.drawLine(x, (h - barH) / 2f, x, (h + barH) / 2f, paint)
            }
        }
    }
}
