package ru.kirov.weather

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import kotlin.math.roundToInt

/** Значки погоды Gismeteo: векторы w_<код>.xml в res/drawable, верхний слой + слой осадков */
object WeatherIcons {
    /**
     * icon — «верхний|нижний», например "n_c3|s1".
     * Картинка вписывается в maxW x maxH пикселей; backdrop — цвет подложки (для светлого фона).
     */
    fun bitmap(c: Context, icon: String, maxW: Int, maxH: Int, backdrop: Int? = null): Bitmap? {
        val parts = icon.split("|")
        val top = drawable(c, parts.getOrNull(0).orEmpty()) ?: return null
        val bottom = drawable(c, parts.getOrNull(1).orEmpty())

        fun units(d: Drawable) = 55f * d.intrinsicHeight / d.intrinsicWidth
        val topU = units(top)
        val total = topU + (bottom?.let { units(it) } ?: 0f)

        val pad = if (backdrop != null) maxH / 12 else 0
        val k = minOf((maxH - 2 * pad) / total, (maxW - 2 * pad) / 55f)
        val w = (55 * k).roundToInt().coerceAtLeast(1)
        val h = (total * k).roundToInt().coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(w + 2 * pad, h + 2 * pad, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (backdrop != null) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = backdrop }
            val r = pad * 2.5f
            canvas.drawRoundRect(RectF(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat()), r, r, paint)
        }
        canvas.translate(pad.toFloat(), pad.toFloat())
        val topPx = (topU * k).roundToInt()
        top.setBounds(0, 0, w, topPx)
        top.draw(canvas)
        bottom?.let {
            it.setBounds(0, topPx, w, h)
            it.draw(canvas)
        }
        return bitmap
    }

    private fun drawable(c: Context, id: String): Drawable? {
        if (id.isEmpty()) return null
        val res = c.resources.getIdentifier("w_" + id.lowercase(), "drawable", c.packageName)
        return if (res == 0) null else c.getDrawable(res)?.mutate()
    }
}
