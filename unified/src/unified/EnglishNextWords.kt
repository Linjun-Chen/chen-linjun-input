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

    data class Lookup(val words: List<String>, val canSupplement: Boolean = false) {
        fun supplement(modelWords: List<String>): List<String> =
            (words.take(1) + modelWords.map(::display) + words).distinct().take(3)
    }

    fun predict(before: String, after: String, atStart: Boolean): List<String> = lookup(before, after, atStart).words

    fun lookup(before: String, after: String, atStart: Boolean): Lookup {
        val next = after.firstOrNull()
        if (next != null && (next.isLetterOrDigit() || next in "'’@_/" ||
                ((next == '.' || next == '-') && after.getOrNull(1)?.isLetterOrDigit() == true))) {
            return Lookup(emptyList())
        }
        val text = before.lowercase(Locale.ROOT).replace('’', '\'')
        val suffix = END_WORDS.find(text) ?: return Lookup(emptyList())
        val tokens = suffix.groupValues[1].split(SPACE)
        // The first token can be a fragment if the editor clipped the text.
        val first = if (suffix.range.first == 0 && !atStart) 1 else 0
        val contexts = buildList {
            if (atStart && OPENING.matches(text.substring(0, suffix.range.first))) {
                add("^ " + tokens.joinToString(" ") to tokens.size)
            }
            for (offset in first until tokens.size) {
                add(tokens.subList(offset, tokens.size).joinToString(" ") to (tokens.size - offset))
            }
        }
        val words = contexts.asSequence().mapNotNull { predictions[it.first] }
            .flatMap { it.splitToSequence('\t') }
            .distinct()
            .take(3)
            .map(::display)
            .toList()
        val longContext = tokens.size - first >= 3 && contexts.none { (key, length) ->
            length >= 3 && key in predictions
        }
        return Lookup(words, longContext)
    }

    companion object {
        private fun display(word: String) =
            if (word == "i" || word.startsWith("i'")) "I" + word.drop(1) else word

        private const val TOKEN = "[a-z]+(?:'[a-z]+)?"
        private val OPENING = Regex("[ \\t\"“‘(]*")
        private val SPACE = Regex("[ \t]+")
        private val END_WORDS = Regex("(?<![\\p{L}\\p{N}'@./_-])((?:$TOKEN[ \t]+){0,3}$TOKEN)[ \t]*\\z")
    }
}
