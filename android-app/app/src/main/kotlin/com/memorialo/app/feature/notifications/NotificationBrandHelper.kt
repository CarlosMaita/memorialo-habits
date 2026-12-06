package com.memorialo.app.feature.notifications

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF

object NotificationBrandHelper {
    const val CLASSIC_ACCENT_COLOR: Int = 0xFF047857.toInt()

    /**
     * Renders the full-color Classic Memorialo 4-tile logo as a crisp Bitmap
     * for Android notification large icons (displays in rich emerald/forest colors).
     */
    fun createClassicLogoBitmap(sizePx: Int = 128): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val s = sizePx.toFloat()
        val bgRadius = s * 0.24f

        // Classic deep forest background badge
        paint.color = 0xFF047857.toInt()
        canvas.drawRoundRect(RectF(0f, 0f, s, s), bgRadius, bgRadius, paint)

        val pad = s * 0.18f
        val gap = s * 0.08f
        val tile = (s - pad * 2f - gap) / 2f
        val tileRadius = tile * 0.24f

        // Top-left: soft mint
        paint.color = 0xFF6EE7B7.toInt()
        canvas.drawRoundRect(RectF(pad, pad, pad + tile, pad + tile), tileRadius, tileRadius, paint)

        // Top-right: bright emerald
        paint.color = 0xFF10B981.toInt()
        canvas.drawRoundRect(RectF(pad + tile + gap, pad, pad + tile * 2f + gap, pad + tile), tileRadius, tileRadius, paint)

        // Bottom-left: medium emerald
        paint.color = 0xFF34D399.toInt()
        canvas.drawRoundRect(RectF(pad, pad + tile + gap, pad + tile, pad + tile * 2f + gap), tileRadius, tileRadius, paint)

        // Bottom-right: crisp light mint-white highlight
        paint.color = 0xFFA7F3D0.toInt()
        canvas.drawRoundRect(
            RectF(pad + tile + gap, pad + tile + gap, pad + tile * 2f + gap, pad + tile * 2f + gap),
            tileRadius,
            tileRadius,
            paint,
        )

        return bitmap
    }
}
