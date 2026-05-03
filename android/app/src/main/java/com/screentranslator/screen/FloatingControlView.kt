package com.screentranslator.screen

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.TextView

class FloatingControlView(context: Context) : FrameLayout(context) {

    private val button: TextView
    private val handler = Handler(Looper.getMainLooper())

    var onTap: (() -> Unit)? = null
    var onDrag: ((dx: Int, dy: Int) -> Unit)? = null
    var onDragEnd: (() -> Unit)? = null
    var onLongPress: (() -> Unit)? = null

    private var initialTouchX = 0f
    private var initialTouchY = 0f
    private var isDragging = false
    private var isLongPressed = false
    private var longPressRunnable: Runnable? = null
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    var isPaused = false
    var isSemiRealtime = false

    init {
        button = TextView(context).apply {
            text = "📷"
            setTextColor(Color.WHITE)
            textSize = 22f
            setPadding(20, 14, 20, 14)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC1976D2"))
                cornerRadius = 24f
            }
        }
        addView(button)
        updateIcon()
        setupTouch()
    }

    fun updateState(paused: Boolean, semiRealtime: Boolean) {
        isPaused = paused
        isSemiRealtime = semiRealtime
        updateIcon()
    }

    private fun updateIcon() {
        button.text = when {
            isPaused -> "▶"
            isSemiRealtime -> "⏸"
            else -> "📷"
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupTouch() {
        setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDragging = false
                    isLongPressed = false
                    scheduleLongPress()
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - initialTouchX
                    val dy = event.rawY - initialTouchY
                    if (!isDragging && (kotlin.math.abs(dx) > touchSlop || kotlin.math.abs(dy) > touchSlop)) {
                        isDragging = true
                        cancelLongPressTimer()
                    }
                    if (isDragging) {
                        onDrag?.invoke(
                            (event.rawX - initialTouchX).toInt(),
                            (event.rawY - initialTouchY).toInt()
                        )
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                    }
                }
                MotionEvent.ACTION_UP -> {
                    cancelLongPressTimer()
                    if (isDragging) {
                        onDragEnd?.invoke()
                    } else if (!isLongPressed) {
                        onTap?.invoke()
                    }
                    isDragging = false
                    isLongPressed = false
                }
            }
            true
        }
    }

    private fun scheduleLongPress() {
        cancelLongPressTimer()
        longPressRunnable = Runnable {
            if (!isDragging) {
                isLongPressed = true
                onLongPress?.invoke()
            }
        }
        handler.postDelayed(longPressRunnable!!, LONG_PRESS_MS)
    }

    private fun cancelLongPressTimer() {
        longPressRunnable?.let { handler.removeCallbacks(it) }
        longPressRunnable = null
    }

    companion object {
        private const val LONG_PRESS_MS = 600L
    }
}
