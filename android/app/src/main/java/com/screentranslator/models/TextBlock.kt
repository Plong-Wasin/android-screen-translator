package com.screentranslator.models

import android.graphics.Rect

data class TextBlock(
    val text: String,
    val boundingBox: Rect,
    val lines: List<TextLine> = emptyList()
)

data class TextLine(
    val text: String,
    val boundingBox: Rect
)
