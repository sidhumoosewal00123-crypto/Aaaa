package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint

object BarcodeHelper {

    fun generateEan13(seed: Long = System.currentTimeMillis()): String {
        val base12 = "896" + (seed % 1_000_000_000L).toString().padStart(9, '0')
        var sum = 0
        for (i in base12.indices) {
            val d = base12[i] - '0'
            sum += if (i % 2 == 0) d else d * 3
        }
        val check = (10 - (sum % 10)) % 10
        return base12 + check
    }

    /**
     * Encodes any alphanumeric code into deterministic bar widths (1=narrow, 2=wide)
     * so labels render cleanly on screen and in PDF/thermal prints.
     */
    fun encodeToPattern(code: String): List<Boolean> {
        val clean = code.ifBlank { "8960000000015" }
        val bars = mutableListOf<Boolean>()
        // Start guard
        bars.addAll(listOf(true, false, true, false))
        clean.forEach { ch ->
            val v = ch.code
            for (bit in 6 downTo 0) {
                val isBar = ((v shr bit) and 1) == 1
                bars.add(isBar)
                if (isBar) bars.add(true) // make 1-bits slightly thicker
                bars.add(false)
            }
        }
        // End guard
        bars.addAll(listOf(true, false, true))
        return bars
    }

    fun createBarcodeBitmap(code: String, width: Int = 360, height: Int = 100): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val pattern = encodeToPattern(code)
        val barWidth = (width - 24f) / pattern.size.coerceAtLeast(1)
        val paint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.FILL
        }
        val textPaint = Paint().apply {
            color = Color.BLACK
            textSize = 18f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }

        var x = 12f
        val barBottom = height - 24f
        pattern.forEach { isBar ->
            if (isBar) {
                canvas.drawRect(x, 8f, x + barWidth, barBottom, paint)
            }
            x += barWidth
        }
        canvas.drawText(code, width / 2f, height - 4f, textPaint)
        return bitmap
    }
}
