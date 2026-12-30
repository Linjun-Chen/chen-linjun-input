// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** A reversible Space correction. Never persist the keys or include them in diagnostic strings. */
class EnglishCorrection private constructor(internal val typed: String, private val result: String) {
    override fun toString() = "EnglishCorrection"

    companion object {
        internal fun fromSpace(keys: String, text: String): EnglishCorrection? {
            if (keys.length !in 2..17 || text.length !in 3..19 || text.last() != ' ') return null
            val word = text.dropLast(1)
            // Two typed letters only qualify if an apostrophe is the entire change.
            // Keep short misspellings, abbreviations and ordinary title casing out of the bar.
            if (keys.length == 2 && (word.length != 3 || word[1] != '\'' ||
                    !word.replace("'", "").equals(keys, ignoreCase = true))) return null
            if (keys.any { it !in 'a'..'z' && it !in 'A'..'Z' } ||
                word.any { it !in 'a'..'z' && it !in 'A'..'Z' && it != '\'' } ||
                word.startsWith(keys, ignoreCase = true) || !singleEdit(keys.lowercase(), word.lowercase())) return null
            return EnglishCorrection(keys, text)
        }

        private fun singleEdit(a: String, b: String): Boolean {
            if (kotlin.math.abs(a.length - b.length) > 1) return false
            val i = a.commonPrefixWith(b).length
            if (a.length > b.length) return a.substring(i + 1) == b.substring(i)
            if (b.length > a.length) return b.substring(i + 1) == a.substring(i)
            if (i == a.length) return false
            return a.substring(i + 1) == b.substring(i + 1) ||
                (i + 1 < a.length && a[i] == b[i + 1] && b[i] == a[i + 1] &&
                    a.substring(i + 2) == b.substring(i + 2))
        }
    }

    /** Validate the preedit and the text boundary using the same snapshot used by tap spacing. */
    internal fun locate(
        composing: String, insert: String, window: CharSequence, start: Int, end: Int, offset: Int,
    ): Pending? {
        if (offset < 0 || start != end || start !in composing.length..window.length) return null
        val i = start - composing.length
        if (window.subSequence(i, start).toString() != composing) return null
        if (composing.isNotEmpty() && composing != typed && composing != result.dropLast(1)) return null
        val left = when (insert) {
            " $result" -> ' '
            result -> {
                if (i == 0 && offset != 0) return null
                val c = window.getOrNull(i - 1)
                if (c != null && !c.isWhitespace() && c !in "([“‘（") return null
                c
            }
            else -> return null
        }
        val right = window.getOrNull(start)
        if (right != null && !right.isWhitespace() && right !in ",!?;)]}”。，！？；）") return null
        val cursor = offset.toLong() + i + insert.length
        if (cursor > Int.MAX_VALUE) return null
        return Pending(typed, result, cursor.toInt(), left, right)
    }

    internal class Pending(
        val typed: String,
        private val result: String,
        val cursor: Int,
        private val left: Char?,
        private val right: Char?,
    ) {
        val from get() = cursor - result.length
        val replacement get() = "$typed "
        val lookBehind get() = result.length + 1

        fun matches(text: CharSequence, start: Int, end: Int, offset: Int): Boolean {
            if (offset < 0 || start != end || start !in result.length..text.length ||
                offset.toLong() + start != cursor.toLong()) return false
            val i = start - result.length
            if (i == 0 && offset != 0) return false
            return text.getOrNull(i - 1) == left && text.getOrNull(start) == right &&
                text.subSequence(i, start).toString() == result
        }
    }
}
