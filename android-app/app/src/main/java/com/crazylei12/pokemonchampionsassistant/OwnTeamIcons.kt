package com.crazylei12.pokemonchampionsassistant

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import java.io.DataInputStream
import kotlin.math.abs
import kotlin.math.roundToInt

internal class OwnTeamIcons(context: Context) {
    private val samples = DataInputStream(context.assets.open("own-grid.bin").buffered()).use { input ->
        List(input.readInt()) { input.readUTF() to ByteArray(768).also(input::readFully) }
    }

    fun identify(bitmap: Bitmap, card: Rect): String? {
        val width = card.width()
        val size = (width * 0.096).roundToInt()
        if (size < 32) return null
        val pixels = IntArray(size * size)
        val grid = IntArray(768)
        val distances = mutableMapOf<String, Int>()
        // The sprite can extend above the card mask, so anchor to its bottom edge.
        for (dx in listOf(0.014, 0.0165, 0.0115)) {
            val left = card.left + (width * dx).roundToInt()
            if (left < 0 || left + size > bitmap.width) continue
            for (offset in listOf(0.285, 0.290, 0.295)) {
                val top = card.bottom - (offset * width).roundToInt()
                if (top < 0 || top + size > bitmap.height) continue
                compare(bitmap, left, top, size, pixels, grid, distances)
            }
            val best = distances.minByOrNull { it.value } ?: continue
            if (best.value <= 18 * grid.size &&
                distances.none { (id, value) -> id != best.key && value - best.value < 2 * grid.size }
            ) return best.key
        }
        return null
    }

    private fun compare(
        bitmap: Bitmap, left: Int, top: Int, size: Int,
        pixels: IntArray, grid: IntArray, distances: MutableMap<String, Int>,
    ) {
        bitmap.getPixels(pixels, 0, size, left, top, size, size)
        for (y in 0..15) for (x in 0..15) {
            var r = 0
            var g = 0
            var b = 0
            var count = 0
            for (j in (y * size + 8) / 16 until ((y + 1) * size + 8) / 16) {
                for (i in (x * size + 8) / 16 until ((x + 1) * size + 8) / 16) {
                    val color = pixels[j * size + i]
                    r += (color shr 16) and 255
                    g += (color shr 8) and 255
                    b += color and 255
                    count++
                }
            }
            val index = (y * 16 + x) * 3
            grid[index] = r / count
            grid[index + 1] = g / count
            grid[index + 2] = b / count
        }
        for ((id, sample) in samples) {
            var error = 0
            for (i in sample.indices) error += abs(grid[i] - (sample[i].toInt() and 255))
            if (error < (distances[id] ?: Int.MAX_VALUE)) distances[id] = error
        }
    }
}
