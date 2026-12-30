// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.ime.candidates.compact

/** Only geometry. No candidate text, user data or selection survives a layout. */
internal data class CompactStripFit(
    val minWidth: Int,
    val grow: Float,
    val stretchIfClipped: Boolean,
) {
    companion object {
        fun measure(
            mode: CompactCandidateMode,
            width: Int,
            spans: Int,
            separator: Int,
            count: Int,
        ): CompactStripFit {
            val columns = spans.coerceAtLeast(1)
            return when (mode) {
                CompactCandidateMode.NEVER_FILL -> CompactStripFit(0, 0f, false)
                CompactCandidateMode.ALWAYS_FILL -> CompactStripFit(0, 1f, false)
                CompactCandidateMode.AUTO_FILL -> {
                    val cell = width.coerceAtLeast(0) / columns
                    val minimum = cell - separator.coerceIn(0, cell)
                    CompactStripFit(minimum, if (count < columns) 0f else 1f, count in 1 until columns)
                }
            }
        }
    }

    /** A second pass may stretch a short, clipped list only once. Its final
     *  visible count must still reach the expanded list on every pass. */
    fun shouldStretch(visible: Int, count: Int): Boolean =
        stretchIfClipped && visible in 1 until count
}

internal class CompactStripPass {
    private var fit: CompactStripFit? = null
    private var checked = false

    fun reset(next: CompactStripFit) {
        fit = next
        checked = false
    }

    fun resized(next: CompactStripFit): Boolean {
        if (next == fit) return false
        reset(next)
        return true
    }

    fun stretch(visible: Int, count: Int): Boolean {
        if (checked || visible <= 0) return false
        checked = true
        return fit?.shouldStretch(visible, count) == true
    }
}
