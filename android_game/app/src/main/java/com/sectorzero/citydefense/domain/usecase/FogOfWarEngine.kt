package com.sectorzero.citydefense.domain.usecase

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class VisionSource(
    val normX: Float,
    val normY: Float,
    val radiusNorm: Float
)

data class FogUpdateResult(
    val grid: ByteArray,
    val exploredPercent: Int,
    val newlyExploredCells: Int
)

/**
 * 3-State Real-Time Strategy Fog of War Engine (pure Kotlin, 60 FPS friendly).
 * - UNEXPLORED (0): Pitch-dark shroud hiding terrain, hives, resource nodes & enemies
 * - EXPLORED   (1): Dimmed tactical memory showing terrain & discovered static structures
 * - VISIBLE    (2): Live active vision revealing all moving zombies, bosses & events
 */
object FogOfWarEngine {

    const val GRID_SIZE = 64
    const val CELL_COUNT = GRID_SIZE * GRID_SIZE

    const val UNEXPLORED: Byte = 0
    const val EXPLORED: Byte = 1
    const val VISIBLE: Byte = 2

    fun createEmptyGrid(): ByteArray = ByteArray(CELL_COUNT) { UNEXPLORED }

    fun recomputeVisibility(
        previousGrid: ByteArray,
        sources: List<VisionSource>
    ): FogUpdateResult {
        val next = ByteArray(CELL_COUNT)
        val hasPrev = previousGrid.size == CELL_COUNT
        for (i in 0 until CELL_COUNT) {
            val prev = if (hasPrev) previousGrid[i] else UNEXPLORED
            next[i] = if (prev == UNEXPLORED) UNEXPLORED else EXPLORED
        }

        var newlyExplored = 0
        for (src in sources) {
            if (src.radiusNorm <= 0f) continue
            val cx = src.normX * GRID_SIZE
            val cy = src.normY * GRID_SIZE
            val rCells = src.radiusNorm * GRID_SIZE
            val rSq = rCells * rCells

            val minX = max(0, floor(cx - rCells).toInt())
            val maxX = min(GRID_SIZE - 1, ceil(cx + rCells).toInt())
            val minY = max(0, floor(cy - rCells).toInt())
            val maxY = min(GRID_SIZE - 1, ceil(cy + rCells).toInt())

            for (gy in minY..maxY) {
                val dy = (gy + 0.5f) - cy
                val dySq = dy * dy
                val rowOffset = gy * GRID_SIZE
                for (gx in minX..maxX) {
                    val dx = (gx + 0.5f) - cx
                    if (dx * dx + dySq <= rSq) {
                        val idx = rowOffset + gx
                        if (next[idx] == UNEXPLORED) {
                            newlyExplored++
                        }
                        next[idx] = VISIBLE
                    }
                }
            }
        }

        var exploredCount = 0
        for (i in 0 until CELL_COUNT) {
            if (next[i] != UNEXPLORED) exploredCount++
        }
        val pct = ((exploredCount * 100f) / CELL_COUNT.toFloat()).roundToInt().coerceIn(0, 100)

        return FogUpdateResult(
            grid = next,
            exploredPercent = pct,
            newlyExploredCells = newlyExplored
        )
    }

    fun getStateAt(grid: ByteArray, normX: Float, normY: Float): Byte {
        if (grid.size != CELL_COUNT) return VISIBLE
        val gx = (normX * GRID_SIZE).toInt().coerceIn(0, GRID_SIZE - 1)
        val gy = (normY * GRID_SIZE).toInt().coerceIn(0, GRID_SIZE - 1)
        return grid[gy * GRID_SIZE + gx]
    }

    fun isExplored(grid: ByteArray, normX: Float, normY: Float): Boolean {
        return getStateAt(grid, normX, normY) != UNEXPLORED
    }

    fun isVisible(grid: ByteArray, normX: Float, normY: Float): Boolean {
        return getStateAt(grid, normX, normY) == VISIBLE
    }

    /** Compact run-length encoding of explored cells for DataStore campaign persistence */
    fun encodeExploredMask(grid: ByteArray): String {
        if (grid.size != CELL_COUNT) return ""
        val sb = StringBuilder(256)
        var i = 0
        while (i < CELL_COUNT) {
            val explored = grid[i] != UNEXPLORED
            var run = 1
            while (i + run < CELL_COUNT && (grid[i + run] != UNEXPLORED) == explored) {
                run++
            }
            sb.append(if (explored) 'E' else 'U').append(run)
            i += run
        }
        return sb.toString()
    }

    fun decodeExploredMask(raw: String): ByteArray {
        val grid = createEmptyGrid()
        if (raw.isBlank()) return grid
        var idx = 0
        var pos = 0
        while (pos < raw.length && idx < CELL_COUNT) {
            val tag = raw[pos++]
            var num = 0
            while (pos < raw.length && raw[pos] in '0'..'9') {
                num = num * 10 + (raw[pos] - '0')
                pos++
            }
            val value = if (tag == 'E') EXPLORED else UNEXPLORED
            val end = min(CELL_COUNT, idx + num)
            while (idx < end) {
                grid[idx++] = value
            }
        }
        return grid
    }
}
