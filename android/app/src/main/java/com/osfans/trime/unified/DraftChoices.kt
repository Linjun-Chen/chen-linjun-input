// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** Manual alternatives for one character explicitly touched in a local draft.
 * No lookup in the host, no lexical preference and no text retained for undo.
 */
internal object DraftChoices {
    private val groups = listOf("他她它", "的地得", "再在", "做作", "哪那", "已以", "需须", "向像象")
    fun options(before: Char): String {
        val choices = groups.firstOrNull { before in it } ?: return ""
        return choices.filterNot { it == before }
    }

    data class Edit(
        val index: Int, val caret: Int, val before: Char, val after: Char, val revision: Long,
    ) {
        fun applies(text: CharSequence, start: Int, end: Int, composing: Boolean, current: Long): Boolean =
            !composing && current == revision && start == caret && end == caret &&
                index in text.indices && (caret == index || caret == index + 1) &&
                text[index] == before && after in options(before)

        fun undo(current: Long): Edit = Edit(index, index + 1, after, before, current)
    }

    /** An exact hit on the left or right half must select the same glyph.
     * Do not clamp a tap on empty space at the end of a line onto a word.
     */
    fun hit(caret: Int, x: Float, leftEdge: Float?, origin: Float, rightEdge: Float?): Int {
        if (caret < 0 || !x.isFinite() || !origin.isFinite()) return -1
        fun inside(a: Float, b: Float): Boolean = a.isFinite() && b.isFinite() &&
            x >= minOf(a, b) && x < maxOf(a, b)
        if (rightEdge != null && inside(origin, rightEdge)) return caret
        if (caret > 0 && leftEdge != null && inside(leftEdge, origin)) return caret - 1
        return -1
    }

    /** Anchor a deliberate glyph hit next to the caret. An unrelated tap
     * keeps Android's usual selection. Subsequent edits recheck revision
     * and selection before offering a replacement.
     */
    fun caretForHit(caret: Int, index: Int, length: Int): Int =
        if (index in 0 until length && caret != index && caret != index + 1) index + 1 else caret

    fun isTap(dx: Float, dy: Float, slop: Int): Boolean =
        kotlin.math.abs(dx) <= slop && kotlin.math.abs(dy) <= slop

    // Bound the temporary character boxes to 4 KiB even for pathological
    // pasted strings with thousands of consecutive invisible characters.
    internal fun glyphWindow(start: Int, end: Int, caret: Int): IntRange {
        if (start < 0 || end <= start || caret < 0) return IntRange.EMPTY
        if (end - start <= 256) return start until end
        if (caret !in start..end) return IntRange.EMPTY
        return maxOf(start, caret - 1) until (if (caret < end) caret + 1 else end)
    }

    /** Test the glyph under the finger on the touched line. A caret just after
     * a wrapped character can legally belong to the next line.
     */
    fun locate(layout: android.text.Layout, caret: Int, x: Float, y: Float, modern: Boolean): Int {
        val text = layout.text
        if (caret !in 0..text.length || !x.isFinite() || !y.isFinite() || y < 0 || y >= layout.height) return -1
        val line = layout.getLineForVertical(y.toInt())
        // The caret Android chooses at a script boundary can be many
        // logical positions away from the visible letter under the finger.
        val window = glyphWindow(layout.getLineStart(line), layout.getLineEnd(line), caret)
        if (window.isEmpty()) return -1
        val start = window.first
        val end = window.last + 1
        val bounds = if (android.os.Build.VERSION.SDK_INT >= 34 && modern) {
            FloatArray((end - start) * 4).also { layout.fillCharacterBounds(start, end, it, 0) }
        } else null
        val path = if (bounds == null) android.graphics.Path() else null
        val rect = if (bounds == null) android.graphics.RectF() else null
        var match = -1
        for (j in start until end) {
            if (groups.none { text[j] in it }) continue
            val left: Float
            val right: Float
            if (bounds != null) {
                val at = 4 * (j - start)
                left = bounds[at]
                right = bounds[at + 2]
            } else {
                layout.getSelectionPath(j, j + 1, path!!)
                // A single character at a soft break produces a selection
                // extending to the view edge and into the following line.
                // Only the ink's line can offer a replacement.
                if (j + 1 == layout.getLineEnd(line) && j + 1 < text.length) {
                    val clip = android.graphics.Path()
                    clip.addRect(
                        layout.getLineLeft(line), layout.getLineTop(line).toFloat(),
                        layout.getLineRight(line), layout.getLineBottom(line).toFloat(),
                        android.graphics.Path.Direction.CW,
                    )
                    if (!path.op(clip, android.graphics.Path.Op.INTERSECT)) continue
                }
                @Suppress("DEPRECATION")
                path.computeBounds(rect!!, true)
                left = rect.left
                right = rect.right
                if (right <= left || right - left > layout.paint.textSize * 1.8f) continue
            }
            if (x >= left && x < right) {
                if (match != -1) return -1
                match = j
            }
        }
        return match
    }

    fun adjacent(text: CharSequence, caret: Int, direction: Int): Int {
        if (caret !in 0..text.length) return -1
        val order = if (direction < 0) intArrayOf(caret, caret - 1) else intArrayOf(caret - 1, caret)
        return order.firstOrNull { it in text.indices && options(text[it]).isNotEmpty() } ?: -1
    }

    fun example(text: CharSequence): Char? {
        // A bounded scan on first display. Only show one of the fixed teaching characters.
        for (index in 0 until minOf(100, text.length)) {
            val letter = text[index]
            if (letter in "他她它") return letter
        }
        return null
    }
}
