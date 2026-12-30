// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** Mirrors the existing candidate font preference. Does not resize keys or change ranking. */
internal object CandidateScale {
    const val MIN = 85
    const val MAX = 140
    private const val STEP = 5
    const val STEPS = (MAX - MIN) / STEP
    val presets = listOf(MIN, 100, 120)
    fun percent(position: Int) = MIN + STEP * position.coerceIn(0, STEPS)
    fun position(value: Int) = (value.coerceIn(MIN, MAX) - MIN + STEP / 2) / STEP
    fun sp(base: Float, value: Int) = base * (value.coerceIn(MIN, MAX) / 100f)
}
