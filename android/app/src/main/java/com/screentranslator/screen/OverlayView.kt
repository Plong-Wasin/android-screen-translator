package com.screentranslator.screen

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.view.View
import com.screentranslator.models.TextBlock

class OverlayView(context: Context) : View(context) {

    private var textBlocks: List<TextBlock> = emptyList()

    private val backgroundPaint = Paint().apply {
        color = Color.WHITE
        alpha = 255 // Fully opaque to prevent OCR feedback loop
        style = Paint.Style.FILL
    }

    private val textPaint = Paint().apply {
        color = Color.BLACK
        textSize = 48f
        style = Paint.Style.FILL
        isAntiAlias = true
        setShadowLayer(10f, 0f, 0f, Color.WHITE) // Add shadow for contrast
    }

    private val borderPaint = Paint().apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 2f
        isAntiAlias = true
    }

    /**
     * Update text blocks to display
     */
    fun setTextBlocks(blocks: List<TextBlock>) {
        textBlocks = blocks
        invalidate() // Trigger redraw
    }

    /**
     * Clear all text blocks
     */
    fun clear() {
        textBlocks = emptyList()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        for (block in textBlocks) {
            drawTextBlock(canvas, block)
        }
    }

    private fun drawTextBlock(canvas: Canvas, block: TextBlock) {
        // Draw background with padding to fully cover original text
        val padded = Rect(
            block.boundingBox.left - 6,
            block.boundingBox.top - 4,
            block.boundingBox.right + 6,
            block.boundingBox.bottom + 4
        )
        canvas.drawRect(padded, backgroundPaint)

        // Draw border
        canvas.drawRect(block.boundingBox, borderPaint)

        // Draw text
        // For better layout, we'll draw each line separately
        if (block.lines.isNotEmpty()) {
            // Draw lines if available (better layout)
            block.lines.forEach { line ->
                canvas.drawText(
                    line.text,
                    line.boundingBox.left.toFloat(),
                    line.boundingBox.top.toFloat() + textPaint.textSize,
                    textPaint
                )
            }
        } else {
            // Fallback: draw the whole block as one text
            canvas.drawText(
                block.text,
                block.boundingBox.left.toFloat(),
                block.boundingBox.top.toFloat() + textPaint.textSize,
                textPaint
            )
        }
    }
}
