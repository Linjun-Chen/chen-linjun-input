// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.ime.candidates.unrolled

/** A decorated row is a single touch target, including both reading and candidate.
 *  Padding only accounts for integer division. Never shrink a row to fit one extra hint. */
internal data class CandidateRowFit(
    val rows: Int,
    val item: Int,
    val divider: Int,
    val top: Int,
    val bottom: Int,
) {
    val stride get() = item + divider

    /** A positive delta scrolls text upwards. Halfway ties advance to the next row. */
    fun settle(firstTop: Int): Int {
        val y = firstTop - top
        val mod = (y % stride + stride) % stride
        return if (mod * 2 <= stride) mod else mod - stride
    }

    companion object {
        fun measure(viewport: Int, minimum: Int, spacing: Int): CandidateRowFit {
            val height = viewport.coerceAtLeast(1)
            val gap = spacing.coerceIn(0, height - 1)
            val min = minimum.coerceIn(1, height)
            val count = (height / (min + gap)).coerceAtLeast(1)
            val pitch = height / count
            val inset = height % count
            return CandidateRowFit(count, pitch - gap, gap, inset / 2, inset - inset / 2)
        }
    }
}
