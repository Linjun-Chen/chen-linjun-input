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

    fun stackActions(widthDp: Int, fontScale: Float) =
        !fits(widthDp, fontScale, fixed = 140, text = 218)

    fun singleColumn(widthDp: Int, fontScale: Float, english: Boolean) =
        !fits(widthDp, fontScale, fixed = 158, text = if (english) 206 else 182)
}
