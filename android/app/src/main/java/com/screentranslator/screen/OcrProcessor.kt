package com.screentranslator.screen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.screentranslator.models.TextBlock
import com.screentranslator.models.TextLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class OcrProcessor(private val context: Context) {

    companion object {
        private const val TAG = "OcrProcessor"
    }

    private val recognizer: TextRecognizer = TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())

    /**
     * Process bitmap and extract text blocks using ML Kit
     */
    suspend fun processBitmap(bitmap: Bitmap): List<TextBlock> = withContext(Dispatchers.IO) {
        try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val result = Tasks.await(recognizer.process(image))

            val textBlocks = result.textBlocks.map { block ->
                TextBlock(
                    text = block.text,
                    boundingBox = block.boundingBox ?: Rect(),
                    lines = block.lines.map { line ->
                        TextLine(
                            text = line.text,
                            boundingBox = line.boundingBox ?: Rect()
                        )
                    }
                )
            }

            Log.d(TAG, "Detected ${textBlocks.size} text blocks")
            textBlocks.forEach { block ->
                Log.d(TAG, "Text: ${block.text}, Box: ${block.boundingBox}")
            }

            textBlocks
        } catch (e: Exception) {
            Log.e(TAG, "Failed to process bitmap", e)
            emptyList()
        }
    }

    /**
     * Map coordinates from bitmap space to screen space
     * This is crucial because bitmap resolution may differ from screen resolution
     */
    fun mapCoordinates(
        bitmapBox: Rect,
        bitmapWidth: Int,
        bitmapHeight: Int,
        screenWidth: Int,
        screenHeight: Int
    ): Rect {
        val scaleX = screenWidth / bitmapWidth.toFloat()
        val scaleY = screenHeight / bitmapHeight.toFloat()

        return Rect(
            (bitmapBox.left * scaleX).toInt(),
            (bitmapBox.top * scaleY).toInt(),
            (bitmapBox.right * scaleX).toInt(),
            (bitmapBox.bottom * scaleY).toInt()
        )
    }

    /**
     * Process bitmap and map all coordinates to screen space
     */
    suspend fun processBitmapWithCoordinates(
        bitmap: Bitmap,
        screenWidth: Int,
        screenHeight: Int
    ): List<TextBlock> {
        val textBlocks = processBitmap(bitmap)

        return textBlocks.map { block ->
            val mappedBox = mapCoordinates(
                block.boundingBox,
                bitmap.width,
                bitmap.height,
                screenWidth,
                screenHeight
            )

            val mappedLines = block.lines.map { line ->
                val mappedLineBox = mapCoordinates(
                    line.boundingBox,
                    bitmap.width,
                    bitmap.height,
                    screenWidth,
                    screenHeight
                )
                TextLine(line.text, mappedLineBox)
            }

            TextBlock(block.text, mappedBox, mappedLines)
        }
    }

    /**
     * Close the recognizer to release resources
     */
    fun close() {
        recognizer.close()
    }
}
