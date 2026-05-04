package com.screentranslator.screen

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View
import com.screentranslator.models.TextBlock

class OverlayView(context: Context) : View(context) {

    private var textBlocks: List<TextBlock> = emptyList()

    private val backgroundPaint = Paint().apply {
        color = Color.WHITE
        alpha = 255
        style = Paint.Style.FILL
    }

    private val borderPaint = Paint().apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 2f
        isAntiAlias = true
    }

    private val textPaint = TextPaint().apply {
        color = Color.BLACK
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    fun setTextBlocks(blocks: List<TextBlock>) {
        textBlocks = blocks
        invalidate()
    }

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
        val padX = 6
        val padY = 4
        val padded = Rect(
            block.boundingBox.left - padX,
            block.boundingBox.top - padY,
            block.boundingBox.right + padX,
            block.boundingBox.bottom + padY
        )
        canvas.drawRect(padded, backgroundPaint)
        canvas.drawRect(padded, borderPaint)

        val boxWidth = block.boundingBox.width()
        val boxHeight = block.boundingBox.height()

        if (boxWidth <= 0 || boxHeight <= 0) return

        val text = block.text
        if (text.isEmpty()) return

        val layout = fitTextInBox(text, boxWidth, boxHeight)

        canvas.save()
        canvas.translate(block.boundingBox.left.toFloat(), block.boundingBox.top.toFloat())
        layout.draw(canvas)
        canvas.restore()
    }

    private fun fitTextInBox(text: String, boxWidth: Int, boxHeight: Int): StaticLayout {
        var textSize = 40f
        val minTextSize = 8f

        while (textSize >= minTextSize) {
            textPaint.textSize = textSize
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, textPaint, boxWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1f)
                .setIncludePad(false)
                .build()

            if (layout.height <= boxHeight) {
                return layout
            }
            textSize -= 1f
        }

        textPaint.textSize = minTextSize
        return StaticLayout.Builder
            .obtain(text, 0, text.length, textPaint, boxWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1f)
            .setIncludePad(false)
            .build()
    }
}
