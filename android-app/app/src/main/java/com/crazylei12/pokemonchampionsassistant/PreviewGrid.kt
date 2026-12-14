package com.crazylei12.pokemonchampionsassistant

import android.content.Context
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.io.DataInputStream
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

internal class PreviewGrid(context: Context) {
    private data class Sample(
        val id: String,
        val showdown: String,
        val name: String,
        val shiny: Boolean,
        val own: ByteArray,
        val opponent: ByteArray,
    )

    private val samples = DataInputStream(context.assets.open("preview-grid.bin").buffered()).use { input ->
        check(ByteArray(8).also(input::readFully).decodeToString() == "GRID0001")
        List(input.readInt()) {
            Sample(
                input.readUTF(), input.readUTF(), input.readUTF(), input.readBoolean(),
                ByteArray(768).also(input::readFully), ByteArray(768).also(input::readFully),
            )
        }
    }

    val size get() = samples.size

    fun rank(frame: Mat, own: Boolean, slot: Int): List<TeamPreviewCandidate>? {
        val w = frame.cols()
        val h = frame.rows()
        val scale = min(w / 1280.0, h / 720.0)
        val tablet = w * 9 < h * 16
        val x = if (own) 367 else if (tablet) 1115 else 1113
        val y = if (tablet) 360 + (224 * slot - 584) / 2.65 else 141.0 + 84 * slot
        // Omit the outer four units of the 72-unit sprite where the button border crosses it.
        val length = (64 * scale).roundToInt()
        if (length < 16) return null
        val left = (w / 2.0 + (x - 640) * scale).roundToInt() - length / 2
        val top = (h / 2.0 + (y - 360) * scale).roundToInt() - length / 2
        fun extract(dx: Int, dy: Int): ByteArray {
            val crop = frame.submat(Rect(left + dx, top + dy, length, length))
            val small = Mat()
            try {
                Imgproc.resize(crop, small, Size(16.0, 16.0), 0.0, 0.0, Imgproc.INTER_AREA)
                return ByteArray(768).also { small.get(0, 0, it) }
            } finally {
                small.release()
                crop.release()
            }
        }
        val query = extract(0, 0)
        val background = if (own) intArrayOf(191, 65, 77) else intArrayOf(50, 7, 122)
        var energy = 0
        for (i in query.indices) energy += abs((query[i].toInt() and 255) - background[i % 3])
        fun distance(sample: Sample, grid: ByteArray): Int {
            val pixels = if (own) sample.own else sample.opponent
            var error = 0
            for (i in grid.indices) {
                error += abs((grid[i].toInt() and 255) - (pixels[i].toInt() and 255))
            }
            return error
        }
        // Stable sorting keeps real artwork ahead of shared-icon aliases on exact ties.
        val coarse = samples.map { it to distance(it, query) }.sortedBy { it.second }
        val uncertain = coarse[1].second - coarse[0].second < query.size * 3
        val refined = if (uncertain || coarse.first().second > query.size * 9) {
            val step = (scale * 1.5).roundToInt().coerceAtLeast(1)
            val shifted = buildList {
                for (dx in -1..1) for (dy in -1..1) {
                    if (dx != 0 || dy != 0) add(extract(dx * step, dy * step))
                }
            }
            coarse.take(32).map { (sample, error) ->
                sample to min(error, shifted.minOf { distance(sample, it) })
            }.sortedBy { it.second }
        } else {
            coarse
        }
        val ranked = refined.distinctBy { it.first.id }.take(3)
        if (ranked.size < 3) return null
        val minimum = ranked.first().second
        if (minimum >= energy * 0.80 || minimum > query.size * 26) return null
        return ranked.mapIndexed { i, (sample, error) ->
            val score = (1.0 - error / (query.size * 90.0)).coerceIn(0.0, 1.0)
            val margin = if (i == 0) (ranked[1].second - error) / (query.size * 90.0) else 0.0
            TeamPreviewCandidate(
                sample.id, sample.showdown, sample.name, score, score, margin,
                "PREVIEW_GRID", if (sample.shiny) "shiny" else "regular", sample.shiny,
            )
        }
    }
}
