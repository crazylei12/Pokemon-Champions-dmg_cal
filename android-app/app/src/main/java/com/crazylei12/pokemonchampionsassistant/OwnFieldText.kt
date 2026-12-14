package com.crazylei12.pokemonchampionsassistant

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

/** Chinese field fallback only when both OCR passes return no candidate. */
internal class OwnFieldText(entries: List<RecognitionEntity>) {
    private class Signature(val ratio: Double, val ink: DoubleArray) {
        fun distance(other: Signature): Double {
            var error = 0.0
            for (i in ink.indices) {
                val diff = ink[i] - other.ink[i]
                error += diff * diff
            }
            return error / ink.size + 0.16 * abs(ln(ratio / other.ratio))
        }
    }

    private val templates = buildList {
        val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 48f
            textLocale = Locale.SIMPLIFIED_CHINESE
        }
        val surface = Bitmap.createBitmap(512, 80, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(surface)
        try {
            for (entry in entries) {
                canvas.drawColor(Color.BLACK)
                canvas.drawText(entry.displayName, 0f, 56f, brush)
                signature(surface, Rect(0, 0, surface.width, surface.height), 128)?.let {
                    add(entry to it)
                }
            }
        } finally {
            surface.recycle()
        }
    }

    fun match(bitmap: Bitmap, card: Rect, field: String): RecognitionEntity? {
        val move = field.startsWith("move")
        val center = when (field) {
            "ability" -> 0.372
            "item" -> 0.63
            else -> 0.14 + field.removePrefix("move").toInt() * 0.233
        }
        val bottomDistance = (1 - center) * 0.258
        val rect = Rect(
            card.left + (card.width() * (if (move) 0.661 else 0.117)).roundToInt(),
            card.bottom - (card.width() * (bottomDistance + 0.024)).roundToInt(),
            card.left + (card.width() * (if (move) 0.982 else 0.54)).roundToInt(),
            card.bottom - (card.width() * (bottomDistance - 0.024)).roundToInt(),
        )
        if (!card.contains(rect)) return null
        val query = signature(bitmap, rect, 190) ?: return null
        val ranked = templates.map { (entity, sample) -> entity to sample.distance(query) }.sortedBy { it.second }
        val best = ranked.firstOrNull() ?: return null
        if (ranked.size < 2 || best.second > 0.125 || ranked[1].second - best.second < 0.032) return null
        return best.first.copy(confidence = 0.85, originalText = "")
    }

    private fun signature(bitmap: Bitmap, rect: Rect, threshold: Int): Signature? {
        val width = rect.width()
        val pixels = IntArray(width * rect.height())
        bitmap.getPixels(pixels, 0, width, rect.left, rect.top, width, rect.height())
        val bounds = Rect()
        for (i in pixels.indices) {
            if (Color.green(pixels[i]) <= threshold) continue
            val x = i % width
            val y = i / width
            bounds.union(x, y, x + 1, y + 1)
        }
        if (bounds.width() < 24 || bounds.height() < 12) return null
        val ink = DoubleArray(24 * 12)
        val counts = IntArray(ink.size)
        for (y in bounds.top until bounds.bottom) for (x in bounds.left until bounds.right) {
            val row = (y - bounds.top) * 12 / bounds.height()
            val column = (x - bounds.left) * 24 / bounds.width()
            val i = row * 24 + column
            counts[i]++
            if (Color.green(pixels[y * width + x]) > threshold) ink[i]++
        }
        for (i in ink.indices) ink[i] /= counts[i].coerceAtLeast(1).toDouble()
        return Signature(bounds.width().toDouble() / bounds.height(), ink)
    }
}
