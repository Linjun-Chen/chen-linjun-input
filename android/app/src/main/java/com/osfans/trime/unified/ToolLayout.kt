// SPDX-License-Identifier: MIT
package com.osfans.trime.unified

/** Widths here are measured pixels inside the keyboard, including in one-handed mode. */
internal object ToolLayout {
    /** A button must always do exactly what its visible caption promised. */
    fun stillValid(sameField: Boolean, allowed: Boolean, wasUndo: Boolean, nowUndo: Boolean) =
        sameField && allowed && wasUndo == nowUndo

    data class Grid(val columns: Int, val width: Int, val gap: Int) {
        fun lines(count: Int) = (count + columns - 1) / columns
        fun start(index: Int, rtl: Boolean): Int {
            val col = index % columns
            val slot = if (rtl) columns - col - 1 else col
            return slot * (width + gap)
        }
    }

    /**
     * A row should not end with one orphan control. Cursor actions are
     * Home, Left, Up, Down, Right, End. On three columns, lay them out as
     * Home, Up, End / Left, Down, Right. Left/Right always describe motion.
     */
    fun editing(available: Int, count: Int, target: Int, gap: Int): Grid {
        val fit = grid(available, count, count, target, gap)
        val limit = (fit.columns downTo 1).first { count % it == 0 }
        return if (fit.columns == limit) fit else grid(available, count, limit, target, gap)
    }

    fun cursorSlot(index: Int, columns: Int): Int = when (columns) {
        3 -> when (index) {
            0 -> 0
            1 -> 3
            2 -> 1
            3 -> 4
            4 -> 5
            else -> 2
        }
        2 -> when (index) {
            0 -> 0
            1 -> 2
            2 -> 4
            3 -> 5
            4 -> 3
            else -> 1
        }
        else -> index
    }

    fun grid(available: Int, count: Int, limit: Int, target: Int, gap: Int): Grid {
        val space = available.coerceAtLeast(0)
        val fit = (space + gap) / (target.coerceAtLeast(1) + gap)
        val columns = fit.coerceIn(1, minOf(limit, count).coerceAtLeast(1))
        return Grid(columns, (space - gap * (columns - 1)) / columns, gap)
    }
}
