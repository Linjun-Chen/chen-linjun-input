// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import java.io.BufferedReader
import java.util.Locale

internal class EnglishNextWords(reader: BufferedReader) {
    private val predictions = reader.useLines { lines ->
        lines.filter { it.contains('\t') && !it.startsWith('#') }.associate { row ->
            val separator = row.indexOf('\t')
            row.substring(0, separator) to row.substring(separator + 1)
        }
    }

    fun predict(before: String, after: String, atStart: Boolean): List<String> {
        val next = after.firstOrNull()
        if (next != null && (next.isLetterOrDigit() || next in "'’@_/" ||
                ((next == '.' || next == '-') && after.getOrNull(1)?.isLetterOrDigit() == true))) {
            return emptyList()
        }
        val text = before.lowercase(Locale.ROOT).replace('’', '\'')
        val suffix = END_WORDS.find(text) ?: return emptyList()
        val tokens = suffix.groupValues[1].split(SPACE)
        // The first token can be a fragment if the editor clipped the text.
        val first = if (suffix.range.first == 0 && !atStart) 1 else 0
        val words = LinkedHashSet<String>(3)
        for (offset in first until tokens.size) {
            val matches = predictions[tokens.subList(offset, tokens.size).joinToString(" ")] ?: continue
            for (word in matches.splitToSequence('\t')) {
                words.add(word)
                if (words.size == 3) break
            }
            if (words.size == 3) break
        }
        return words.map { if (it == "i" || it.startsWith("i'")) "I" + it.drop(1) else it }
    }

    companion object {
        private const val TOKEN = "[a-z]+(?:'[a-z]+)?"
        private val SPACE = Regex("[ \t]+")
        private val END_WORDS = Regex("(?<![\\p{L}\\p{N}'@./_-])((?:$TOKEN[ \t]+){0,3}$TOKEN)[ \t]*\\z")
    }
}
