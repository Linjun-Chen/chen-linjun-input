// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** Reflow before the common keyboard commands start competing with the title. */
internal object SettingsMeasure {
    private fun fits(widthDp: Int, fontScale: Float, fixed: Int, text: Int) =
        widthDp >= fixed + text * fontScale.coerceAtLeast(1f)

    // Only the caption collapses. A 48 dp target and a spoken label are retained.
    fun compactHeader(widthDp: Int, fontScale: Float, english: Boolean) =
        !fits(widthDp, fontScale, fixed = 144, text = if (english) 256 else 186)

    // Preserve the user's type scale. Tighten the base size a little, then wrap normally.
    fun titleSize(widthDp: Int, fontScale: Float, english: Boolean): Int {
        val compact = compactHeader(widthDp, fontScale, english)
        return if (english) {
            if (compact) 19 else 21
        } else {
            if (compact) 20 else 22
        }
    }

    fun compactDetail(widthDp: Int, fontScale: Float, english: Boolean) =
        !fits(widthDp, fontScale, fixed = 164, text = if (english) 353 else 226)

    // A sticky preview is useful only when the scroll area still fits multiple rows.
    fun pinPreview(heightDp: Int, fontScale: Float) =
        fits(heightDp, fontScale, fixed = 344, text = 194)

    fun stackActions(widthDp: Int, fontScale: Float) =
        !fits(widthDp, fontScale, fixed = 140, text = 218)

    // Keep the exercise picker above the field when the soft keyboard is open.
    fun stackedPractice(widthDp: Int, fontScale: Float, english: Boolean) =
        !fits(widthDp, fontScale, fixed = 100, text = if (english) 278 else 184)

    data class PracticeInsets(val above: Int, val below: Int)

    // Preserve the editable field on very short displays. A visible phonetic
    // line needs clearance above the keyboard even when it floats over content.
    fun practiceInsets(
        viewport: Int, field: Int, prompt: Int, header: Int, clearance: Int, actionRow: Int = 0,
    ): PracticeInsets {
        val room = (viewport - field).coerceAtLeast(0)
        val below = clearance.coerceIn(0, room)
        val above = maxOf(prompt, header).coerceIn(0, room - below)
        // Only request a complete action row. In landscape and with large text
        // the lesson, the editable line and keyboard clearance take priority.
        val extra = if (actionRow in 1..(room - below - above)) actionRow else 0
        return PracticeInsets(above, below + extra)
    }

    fun singleColumn(widthDp: Int, fontScale: Float, english: Boolean) =
        !fits(widthDp, fontScale, fixed = 158, text = if (english) 206 else 182)
}
