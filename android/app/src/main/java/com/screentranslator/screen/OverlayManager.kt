package com.screentranslator.screen

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.screentranslator.models.TextBlock

class OverlayManager(private val context: Context) {

    companion object {
        private const val TAG = "OverlayManager"
        private const val PREFS_NAME = "overlay_prefs"
        private const val KEY_BUTTON_X = "button_x"
        private const val KEY_BUTTON_Y = "button_y"
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var overlayView: OverlayView? = null
    private var floatingControl: FloatingControlView? = null
    private var floatingParams: WindowManager.LayoutParams? = null
    private var clearButton: TextView? = null
    private var menuPanel: LinearLayout? = null

    private var captureCallback: (() -> Unit)? = null
    private var pauseCallback: (() -> Unit)? = null
    private var resumeCallback: (() -> Unit)? = null
    private var stopCallback: (() -> Unit)? = null
    private var clearCallback: (() -> Unit)? = null
    private var toggleModeCallback: (() -> Unit)? = null

    private var isPaused = false
    private var isSemiRealtime = false
    private var menuVisible = false
    private var hasTextOverlay = false

    fun checkPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else {
            true
        }
    }

    fun setCaptureCallback(callback: () -> Unit) { captureCallback = callback }
    fun setPauseCallback(callback: () -> Unit) { pauseCallback = callback }
    fun setResumeCallback(callback: () -> Unit) { resumeCallback = callback }
    fun setStopCallback(callback: () -> Unit) { stopCallback = callback }
    fun setClearCallback(callback: () -> Unit) { clearCallback = callback }
    fun setToggleModeCallback(callback: () -> Unit) { toggleModeCallback = callback }

    fun setSemiRealtime(semiRealtime: Boolean) {
        isSemiRealtime = semiRealtime
        mainHandler.post {
            floatingControl?.updateState(isPaused, isSemiRealtime)
        }
    }

    fun showOverlay() {
        if (!checkPermission()) {
            Log.e(TAG, "Overlay permission not granted")
            return
        }
        mainHandler.post {
            showTextOverlay()
            showFloatingControl()
        }
    }

    private fun showTextOverlay() {
        if (overlayView != null) return
        overlayView = OverlayView(context)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        try {
            windowManager.addView(overlayView, params)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to show text overlay", e)
            overlayView = null
        }
    }

    private fun showFloatingControl() {
        if (floatingControl != null) return

        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getMetrics(metrics)

        floatingControl = FloatingControlView(context).apply {
            updateState(isPaused, isSemiRealtime)

            onTap = {
                if (menuVisible) {
                    hideMenu()
                } else if (isSemiRealtime) {
                    if (isPaused) {
                        isPaused = false
                        updateState(false, true)
                        resumeCallback?.invoke()
                    } else {
                        isPaused = true
                        updateState(true, true)
                        pauseCallback?.invoke()
                    }
                } else {
                    captureCallback?.invoke()
                }
            }

            onDrag = { dx, dy ->
                floatingParams?.let { params ->
                    params.x += dx
                    params.y += dy
                    try {
                        windowManager.updateViewLayout(this@apply, params)
                    } catch (_: Exception) {}
                }
            }

            onDragEnd = {
                floatingParams?.let { params ->
                    val centerX = params.x + width / 2
                    val snapX = if (centerX < metrics.widthPixels / 2) 24 else metrics.widthPixels - width - 24
                    animateSnap(params, snapX, params.y)
                }
            }

            onLongPress = {
                if (menuVisible) hideMenu() else showMenu()
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        params.x = prefs.getInt(KEY_BUTTON_X, metrics.widthPixels - 200)
        params.y = prefs.getInt(KEY_BUTTON_Y, metrics.heightPixels - 200)

        floatingParams = params
        try {
            windowManager.addView(floatingControl, params)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to show floating control", e)
            floatingControl = null
            floatingParams = null
        }
    }

    /**
     * Show the clear (X) button. Only called when text overlay has content.
     */
    private fun showClearButton() {
        if (clearButton != null) return

        clearButton = TextView(context).apply {
            text = "✕"
            setTextColor(Color.WHITE)
            textSize = 16f
            gravity = android.view.Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CCF44336"))
                shape = GradientDrawable.OVAL
            }
            setOnClickListener {
                clearCallback?.invoke()
            }
        }

        val size = 110
        val params = WindowManager.LayoutParams(
            size, size,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.END
        params.x = 16
        params.y = 60

        try {
            windowManager.addView(clearButton, params)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to show clear button", e)
            clearButton = null
        }
    }

    private fun hideClearButton() {
        clearButton?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
            clearButton = null
        }
    }

    private fun showMenu() {
        if (menuPanel != null) return
        menuVisible = true

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E0333333"))
                cornerRadius = 16f
            }
            setPadding(8, 8, 8, 8)
        }

        // Toggle mode button
        val modeLabel = if (isSemiRealtime) "📷 On-Demand" else "⏱ Semi Realtime"
        val modeBtn = TextView(context).apply {
            text = modeLabel
            setTextColor(Color.WHITE)
            textSize = 14f
            setPadding(24, 16, 24, 16)
            setOnClickListener {
                toggleModeCallback?.invoke()
                hideMenu()
            }
        }
        container.addView(modeBtn)

        // Stop button
        val stopBtn = TextView(context).apply {
            text = "⏹ Stop"
            setTextColor(Color.parseColor("#F44336"))
            textSize = 14f
            setPadding(24, 16, 24, 16)
            setOnClickListener {
                stopCallback?.invoke()
                hideMenu()
            }
        }
        container.addView(stopBtn)

        menuPanel = container

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        floatingParams?.let { fp ->
            params.x = maxOf(0, fp.x - 220)
            params.y = fp.y
        }

        try {
            windowManager.addView(menuPanel, params)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to show menu", e)
            menuPanel = null
            menuVisible = false
        }

        mainHandler.postDelayed({ hideMenu() }, 5000)
    }

    private fun hideMenu() {
        menuVisible = false
        menuPanel?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
        }
        menuPanel = null
    }

    fun updateOverlay(blocks: List<TextBlock>) {
        mainHandler.post {
            overlayView?.setTextBlocks(blocks)
            overlayView?.visibility = View.VISIBLE
            hasTextOverlay = blocks.isNotEmpty()
            if (hasTextOverlay) {
                showClearButton()
            }
        }
    }

    /**
     * Animate the floating button to snap to the nearest horizontal edge.
     */
    private fun animateSnap(params: WindowManager.LayoutParams, targetX: Int, targetY: Int) {
        val startX = params.x
        val startY = params.y
        val duration = 200L
        val startTime = System.currentTimeMillis()

        val runnable = object : Runnable {
            override fun run() {
                val elapsed = System.currentTimeMillis() - startTime
                val t = (elapsed.toFloat() / duration).coerceIn(0f, 1f)
                // Ease-out interpolation
                val ease = 1f - (1f - t) * (1f - t)

                params.x = (startX + (targetX - startX) * ease).toInt()
                params.y = (startY + (targetY - startY) * ease).toInt()

                try {
                    windowManager.updateViewLayout(floatingControl, params)
                } catch (_: Exception) {}

                if (t < 1f) {
                    mainHandler.postDelayed(this, 16)
                } else {
                    prefs.edit().putInt(KEY_BUTTON_X, params.x).putInt(KEY_BUTTON_Y, params.y).apply()
                }
            }
        }
        mainHandler.post(runnable)
    }

    fun setTextOverlayVisible(visible: Boolean) {
        mainHandler.post {
            overlayView?.visibility = if (visible) View.VISIBLE else View.INVISIBLE
        }
    }

    /**
     * Clear text overlay only (keep floating control). Also hides the X button.
     */
    fun clearTextOnly() {
        mainHandler.post {
            overlayView?.clear()
            hasTextOverlay = false
            hideClearButton()
        }
    }

    fun hideOverlay() {
        mainHandler.post {
            hideMenu()
            hideTextOverlay()
            hideFloatingControl()
            hideClearButton()
            isPaused = false
            hasTextOverlay = false
        }
    }

    private fun hideTextOverlay() {
        overlayView?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
            overlayView = null
        }
    }

    private fun hideFloatingControl() {
        floatingControl?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
            floatingControl = null
            floatingParams = null
        }
    }

    fun clearOverlay() {
        mainHandler.post {
            overlayView?.clear()
            hasTextOverlay = false
            hideClearButton()
        }
    }

    fun isOverlayShowing(): Boolean = overlayView != null

    private fun overlayType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }
}
