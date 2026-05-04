package com.screentranslator.screen

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

class ScreenCaptureService(private val context: Context) {

    companion object {
        private const val TAG = "ScreenCapture"
        const val REQUEST_CODE = 1001
    }

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var handler: Handler? = null
    private var isRunning = false
    private var captureCallback: ((Bitmap) -> Unit)? = null
    private var errorCallback: ((String) -> Unit)? = null

    // Called before each capture so caller can hide overlay to avoid OCR feedback loop
    var onBeforeCapture: (() -> Unit)? = null

    var isInitialized: Boolean = false
        private set

    // Keep last captured bitmap for AI processing
    var lastBitmap: Bitmap? = null
        private set

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val projectionManager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager

    fun getPermissionIntent(): Intent {
        return projectionManager.createScreenCaptureIntent()
    }

    /**
     * Start capture using an already-created MediaProjection.
     * The projection must have been obtained inside a running foreground service
     * (required on Android 14+).
     */
    fun startWithProjection(
        projection: MediaProjection,
        callback: (Bitmap) -> Unit,
        onError: ((String) -> Unit)? = null,
        onInitialized: (() -> Unit)? = null
    ) {
        Log.d(TAG, "startWithProjection() called")
        this.captureCallback = callback
        this.errorCallback = onError
        this.mediaProjection = projection

        try {
            // Android 14+ requires registering a callback BEFORE creating VirtualDisplay
            val mainHandler = Handler(Looper.getMainLooper())
            mediaProjection?.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    Log.d(TAG, "MediaProjection stopped by system")
                    isRunning = false
                    isInitialized = false
                }
            }, mainHandler)

            setupVirtualDisplay()

            Log.d(TAG, "VirtualDisplay ready, calling onInitialized")
            onInitialized?.invoke()
        } catch (e: Exception) {
            Log.e(TAG, "Failed during screen capture setup", e)
            onError?.invoke("Failed to setup VirtualDisplay: ${e.message}")
        }
    }

    // Throws on failure — caller's try-catch handles it, preventing onInitialized from firing
    private fun setupVirtualDisplay() {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getMetrics(metrics)

        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi

        Log.d(TAG, "Setting up VirtualDisplay: ${width}x$height, density: $density")

        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)

        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "ScreenCapture",
            width, height, density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface,
            null,
            null
        )

        handler = Handler(Looper.getMainLooper())
        isInitialized = true

        Log.d(TAG, "VirtualDisplay setup complete, isInitialized: $isInitialized")
    }

    private val captureRunnable = object : Runnable {
        override fun run() {
            if (!isRunning) return

            try {
                val image = imageReader?.acquireLatestImage()
                if (image != null) {
                    val bitmap = imageToBitmap(image)
                    if (bitmap != null) {
                        captureCallback?.invoke(bitmap)
                    }
                    image.close()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error in capture loop", e)
            }

            handler?.postDelayed(this, 500)
        }
    }

    fun captureSingleFrame(callback: (Bitmap) -> Unit, onError: ((String) -> Unit)? = null) {
        Log.d(TAG, "captureSingleFrame called, isInitialized: $isInitialized")

        if (!isInitialized || imageReader == null) {
            val error = "Screen capture not initialized. Call startCapture first."
            Log.e(TAG, error)
            onError?.invoke(error)
            return
        }

        try {
            val image = imageReader?.acquireLatestImage()
            if (image != null) {
                val bitmap = imageToBitmap(image)
                if (bitmap != null) {
                    lastBitmap = bitmap
                    callback.invoke(bitmap)
                } else {
                    onError?.invoke("Failed to create bitmap from image")
                }
                image.close()
            } else {
                onError?.invoke("No image available. Screen capture may not be running.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error capturing single frame", e)
            onError?.invoke("Error capturing frame: ${e.message}")
        }
    }

    fun startContinuousCapture(intervalMs: Long, callback: (Bitmap) -> Unit) {
        Log.d(TAG, "startContinuousCapture called, isInitialized: $isInitialized")

        if (!isInitialized) {
            Log.e(TAG, "Cannot start continuous capture - not initialized")
            return
        }

        this.captureCallback = callback
        isRunning = true
        handler = Handler(Looper.getMainLooper())

        Log.d(TAG, "Starting continuous capture loop with interval: ${intervalMs}ms")
        handler?.post(captureRunnable)
    }

    fun pauseContinuousCapture() {
        isRunning = false
        handler?.removeCallbacksAndMessages(null)
        Log.d(TAG, "Continuous capture paused")
    }

    fun resumeContinuousCapture(callback: (Bitmap) -> Unit) {
        this.captureCallback = callback
        isRunning = true
        handler = Handler(Looper.getMainLooper())
        Log.d(TAG, "Continuous capture resumed")
        handler?.post(captureRunnable)
    }

    fun getLastBitmapAsBase64(): String? {
        val bitmap = lastBitmap ?: return null
        return try {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, stream)
            Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to convert bitmap to base64", e)
            null
        }
    }

    fun stopCapture() {
        isRunning = false
        isInitialized = false
        lastBitmap = null
        handler?.removeCallbacksAndMessages(null)
        handler = null

        virtualDisplay?.release()
        virtualDisplay = null

        imageReader?.close()
        imageReader = null

        mediaProjection?.stop()
        mediaProjection = null

        Log.d(TAG, "Screen capture stopped")
    }

    private fun imageToBitmap(image: Image): Bitmap? {
        return try {
            val planes = image.planes
            val buffer: ByteBuffer = planes[0].buffer
            val pixelStride = planes[0].pixelStride
            val rowStride = planes[0].rowStride
            val rowPadding = rowStride - pixelStride * image.width

            val bitmap = Bitmap.createBitmap(
                image.width + rowPadding / pixelStride,
                image.height,
                Bitmap.Config.ARGB_8888
            )
            bitmap.copyPixelsFromBuffer(buffer)
            bitmap
        } catch (e: Exception) {
            Log.e(TAG, "Failed to convert image to bitmap", e)
            null
        }
    }
}
