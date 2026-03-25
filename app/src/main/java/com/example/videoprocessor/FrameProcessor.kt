package com.example.videoprocessor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint

enum class ProcessingMode(val label: String) {
    CONTRAST_BRIGHTNESS("Contrast/Brightness"),
    GRAY_SCALE("Gray Scale"),
    INVERT("Invert")
}

object FrameProcessor {

    /**
     * Apply the selected processing to [source] and return a new Bitmap.
     *
     * [alpha] is the per-channel multiplier (contrast).
     * [beta]  is the per-channel additive offset (brightness), in 0-255 units.
     */
    fun process(source: Bitmap, mode: ProcessingMode, alpha: Float, beta: Float): Bitmap {
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.colorFilter = ColorMatrixColorFilter(buildColorMatrix(mode, alpha, beta))
        canvas.drawBitmap(source, 0f, 0f, paint)
        return result
    }

    private fun buildColorMatrix(mode: ProcessingMode, alpha: Float, beta: Float): ColorMatrix =
        when (mode) {
            ProcessingMode.CONTRAST_BRIGHTNESS -> ColorMatrix(
                floatArrayOf(
                    alpha, 0f,    0f,    0f, beta,
                    0f,    alpha, 0f,    0f, beta,
                    0f,    0f,    alpha, 0f, beta,
                    0f,    0f,    0f,    1f, 0f
                )
            )
            ProcessingMode.GRAY_SCALE -> ColorMatrix().apply { setSaturation(0f) }
            ProcessingMode.INVERT -> ColorMatrix().apply {
                setSaturation(0f)
                postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            -1f, 0f,  0f,  0f, 255f,
                            0f,  -1f, 0f,  0f, 255f,
                            0f,  0f,  -1f, 0f, 255f,
                            0f,  0f,  0f,  1f, 0f
                        )
                    )
                )
            }
        }
}
