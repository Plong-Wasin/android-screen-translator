package com.screentranslator

import android.app.Activity
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import com.facebook.react.bridge.*
import com.facebook.react.modules.core.DeviceEventManagerModule
import com.screentranslator.models.TextBlock
import com.screentranslator.screen.OcrProcessor
import com.screentranslator.screen.OverlayManager
import com.screentranslator.screen.ScreenCaptureService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray

class ScreenTranslatorModule(reactContext: ReactApplicationContext)
    : ReactContextBaseJavaModule(reactContext) {

    companion object {
        private const val TAG = "ScreenTranslatorModule"
        const val REQUEST_CODE = 1001
        var lastPermissionResult: Pair<Int, Intent?>? = null

        // Static reference for permission result routing from MainActivity
        var instance: ScreenTranslatorModule? = null
            private set
    }

    private val screenCapture = ScreenCaptureService(reactContext)
    private val ocrProcessor = OcrProcessor(reactContext)
    private val overlayManager = OverlayManager(reactContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var currentMode: String = "on-demand"
    private var isSemiRealtime = false
    private var screenWidth: Int = 0
    private var screenHeight: Int = 0

    init {
        instance = this
    }

    override fun getName(): String = "ScreenTranslator"

    @ReactMethod
    fun requestCapturePermission(promise: Promise) {
        try {
            val intent = screenCapture.getPermissionIntent()
            getCurrentActivity()?.startActivityForResult(intent, REQUEST_CODE)
            promise.resolve(null)
        } catch (e: Exception) {
            promise.reject("PERMISSION_ERROR", e.message)
        }
    }

    @ReactMethod
    fun startCapture(mode: String, promise: Promise) {
        try {
            Log.d(TAG, "startCapture called with mode: $mode")
            emitLog("Starting capture with mode: $mode")

            val permissionResult = lastPermissionResult
            if (permissionResult == null) {
                Log.d(TAG, "No permission result stored, requesting now...")
                emitLog("No permission - requesting screen capture permission...")
                val intent = screenCapture.getPermissionIntent()
                getCurrentActivity()?.startActivityForResult(intent, REQUEST_CODE)
                promise.resolve("Permission requested. Please grant permission and try again.")
                return
            }

            if (permissionResult.first != Activity.RESULT_OK) {
                Log.d(TAG, "Permission denied (resultCode=${permissionResult.first}), requesting again...")
                emitLog("Permission denied - requesting screen capture permission...")
                lastPermissionResult = null
                val intent = screenCapture.getPermissionIntent()
                getCurrentActivity()?.startActivityForResult(intent, REQUEST_CODE)
                promise.resolve("Permission requested. Please grant permission and try again.")
                return
            }

            lastPermissionResult = null

            currentMode = mode
            isSemiRealtime = mode == "semi-realtime"

            val metrics = DisplayMetrics()
            val windowManager = reactApplicationContext.getSystemService(android.content.Context.WINDOW_SERVICE) as android.view.WindowManager
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getMetrics(metrics)
            screenWidth = metrics.widthPixels
            screenHeight = metrics.heightPixels

            Log.d(TAG, "Screen dimensions: ${screenWidth}x$screenHeight")
            emitLog("Screen size: ${screenWidth}x$screenHeight")

            overlayManager.setSemiRealtime(mode == "semi-realtime")

            // Capture callback (on-demand mode: tap captures a frame)
            // Hide overlay before capture to avoid OCR feedback loop
            overlayManager.setCaptureCallback {
                overlayManager.setTextOverlayVisible(false)
                Handler(Looper.getMainLooper()).postDelayed({
                    screenCapture.captureSingleFrame(
                        callback = { bitmap -> processFrame(bitmap) },
                        onError = { error ->
                            emitLog("ERROR: $error")
                            overlayManager.setTextOverlayVisible(true)
                        }
                    )
                }, 150)
            }

            // Pause/Resume callbacks (semi-realtime mode)
            overlayManager.setPauseCallback {
                screenCapture.pauseContinuousCapture()
                emitLog("Capture paused")
            }
            overlayManager.setResumeCallback {
                screenCapture.resumeContinuousCapture { bitmap -> processFrame(bitmap) }
                emitLog("Capture resumed")
            }

            // Clear (X) button: clear text overlay only, keep capture running
            overlayManager.setClearCallback {
                overlayManager.clearTextOnly()
                emitLog("Text overlay cleared")
            }

            // Long-press menu: stop capture
            overlayManager.setStopCallback { stopFromOverlay() }

            // Long-press menu: toggle mode
            overlayManager.setToggleModeCallback { toggleMode() }

            overlayManager.showOverlay()
            emitLog("Overlay shown")

            val captureData = permissionResult.second!!

            ScreenCaptureNotificationService.startForCapture(
                reactApplicationContext,
                permissionResult.first,
                captureData,
                onReady = { projection ->
                    emitLog("Foreground service started, MediaProjection ready")
                    Log.d(TAG, "Received MediaProjection from service, setting up VirtualDisplay")

                    screenCapture.startWithProjection(
                        projection,
                        { bitmap -> processFrame(bitmap) },
                        onError = { error ->
                            Log.e(TAG, "Screen capture error: $error")
                            emitLog("ERROR: Screen capture failed - $error")
                            promise.reject("CAPTURE_ERROR", error)
                        },
                        onInitialized = {
                            Log.d(TAG, "Screen capture initialized successfully")

                            when (mode) {
                                "semi-realtime" -> {
                                    screenCapture.startContinuousCapture(500) { bitmap ->
                                        processFrame(bitmap)
                                    }
                                    emitLog("Semi-realtime mode started (auto-captures every 500ms)")
                                }
                                else -> {
                                    emitLog("On-demand mode ready - press floating Capture button")
                                }
                            }

                            emitLog("Capture started successfully")
                            promise.resolve(null)
                        }
                    )
                },
                onError = { error ->
                    Log.e(TAG, "Failed to start foreground service: $error")
                    emitLog("ERROR: $error")
                    promise.reject("CAPTURE_ERROR", error)
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start capture", e)
            emitLog("ERROR: Failed to start capture - ${e.message}")
            promise.reject("CAPTURE_ERROR", e.message)
        }
    }

    @ReactMethod
    fun captureSingleFrame(promise: Promise) {
        try {
            Log.d(TAG, "captureSingleFrame called")
            emitLog("Capturing single frame...")

            screenCapture.captureSingleFrame(
                callback = { bitmap -> processFrame(bitmap) },
                onError = { error ->
                    Log.e(TAG, "Capture single frame error: $error")
                    emitLog("ERROR: $error")
                }
            )

            promise.resolve(null)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to capture single frame", e)
            emitLog("ERROR: Failed to capture frame - ${e.message}")
            promise.reject("CAPTURE_ERROR", e.message)
        }
    }

    @ReactMethod
    fun stopCapture(promise: Promise) {
        try {
            screenCapture.stopCapture()
            overlayManager.hideOverlay()
            ScreenCaptureNotificationService.stop(reactApplicationContext)
            lastPermissionResult = null
            emitLog("Capture stopped")
            promise.resolve(null)
        } catch (e: Exception) {
            promise.reject("STOP_ERROR", e.message)
        }
    }

    @ReactMethod
    fun checkOverlayPermission(promise: Promise) {
        val hasPermission = overlayManager.checkPermission()
        promise.resolve(hasPermission)
    }

    @ReactMethod
    fun isCaptureActive(promise: Promise) {
        promise.resolve(screenCapture.isInitialized)
    }

    /**
     * Called from MainActivity.onActivityResult to store the result and
     * emit onPermissionGranted so React Native auto-starts capture.
     */
    fun handlePermissionResult(resultCode: Int, data: Intent?) {
        lastPermissionResult = Pair(resultCode, data)
        if (resultCode == Activity.RESULT_OK && data != null) {
            Log.d(TAG, "Screen capture permission granted")
            emitLog("Screen capture permission granted")
            emitPermissionEvent(true)
        } else {
            Log.e(TAG, "Screen capture permission denied")
            emitLog("Screen capture permission denied")
            emitPermissionEvent(false)
        }
    }

    /**
     * Toggle between on-demand and semi-realtime mode from overlay menu.
     */
    private fun toggleMode() {
        if (isSemiRealtime) {
            // Switch to on-demand: stop continuous capture
            screenCapture.pauseContinuousCapture()
            isSemiRealtime = false
            currentMode = "on-demand"
            overlayManager.setSemiRealtime(false)
            emitLog("Switched to on-demand mode")
        } else {
            // Switch to semi-realtime: start continuous capture
            isSemiRealtime = true
            currentMode = "semi-realtime"
            overlayManager.setSemiRealtime(true)
            screenCapture.resumeContinuousCapture { bitmap -> processFrame(bitmap) }
            emitLog("Switched to semi-realtime mode")
        }
        // Notify React side of mode change
        try {
            reactApplicationContext
                .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter::class.java)
                .emit("onModeChanged", currentMode)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to emit mode change", e)
        }
    }

    /**
     * Stop capture triggered from overlay (close button or long-press menu).
     */
    private fun stopFromOverlay() {
        try { screenCapture.stopCapture() } catch (_: Exception) {}
        try { overlayManager.hideOverlay() } catch (_: Exception) {}
        try { ScreenCaptureNotificationService.stop(reactApplicationContext) } catch (_: Exception) {}
        lastPermissionResult = null
        emitLog("Capture stopped from overlay")
        emitCaptureStopped()
    }

    /**
     * Called from MainActivity.onResume() to sync capture state with React Native.
     * Handles the case where overlay stop happened while app was in background.
     */
    fun syncCaptureState() {
        val active = screenCapture.isInitialized
        if (!active) {
            emitCaptureStopped()
        }
    }

    private fun emitCaptureStopped() {
        try {
            reactApplicationContext
                .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter::class.java)
                .emit("onCaptureStopped", true)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to emit onCaptureStopped", e)
        }
    }

    private fun processFrame(bitmap: android.graphics.Bitmap) {
        scope.launch {
            try {
                Log.d(TAG, "Processing frame: ${bitmap.width}x${bitmap.height}")
                emitLog("Processing frame: ${bitmap.width}x${bitmap.height}")

                val textBlocks = ocrProcessor.processBitmapWithCoordinates(
                    bitmap,
                    screenWidth,
                    screenHeight
                )

                Log.d(TAG, "OCR detected ${textBlocks.size} text blocks")
                emitLog("OCR detected ${textBlocks.size} text blocks")

                emitTextBlocks("onTextDetected", textBlocks)
                overlayManager.updateOverlay(textBlocks)
                emitLog("Overlay updated with ${textBlocks.size} blocks")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to process frame", e)
                emitLog("ERROR: Failed to process frame - ${e.message}")
            }
        }
    }

    private fun emitTextBlocks(eventName: String, data: List<TextBlock>) {
        try {
            val jsonArray = JSONArray()
            data.forEach { block ->
                val blockJson = org.json.JSONObject().apply {
                    put("text", block.text)
                    put("boundingBox", org.json.JSONObject().apply {
                        put("left", block.boundingBox.left)
                        put("top", block.boundingBox.top)
                        put("right", block.boundingBox.right)
                        put("bottom", block.boundingBox.bottom)
                    })
                }
                jsonArray.put(blockJson)
            }

            reactApplicationContext
                .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter::class.java)
                .emit(eventName, jsonArray.toString())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to emit event", e)
        }
    }

    private fun emitPermissionEvent(granted: Boolean) {
        try {
            reactApplicationContext
                .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter::class.java)
                .emit("onPermissionGranted", granted)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to emit permission event", e)
        }
    }

    private fun emitLog(message: String) {
        try {
            reactApplicationContext
                .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter::class.java)
                .emit("onLog", message)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to emit log", e)
        }
    }

    override fun invalidate() {
        super.invalidate()
        screenCapture.stopCapture()
        overlayManager.hideOverlay()
        ScreenCaptureNotificationService.stop(reactApplicationContext)
        ocrProcessor.close()
        instance = null
    }
}
