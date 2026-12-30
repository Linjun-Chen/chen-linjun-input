// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import java.io.BufferedReader
import java.util.Locale

/** A read-only glossary, consulted only by the opt-in English next-word bar. */
internal class EnglishPhraseHints(reader: BufferedReader) {
    private val index = reader.useLines { rows ->
        rows.associate { row ->
            val tab = row.indexOf('\t')
            require(tab > 0 && row[tab + 1] in "01" && row[tab + 2] == '\t')
            row.substring(0, tab) to row.substring(tab + 1)
        }
    }

    /** The first page is stable. Switching pages itself never commits a word. */
    data class Menu(
        val words: List<String>,
        val extra: List<String> = emptyList(),
        val expanded: Boolean = false,
    ) {
        fun turn(): Menu = if (extra.isEmpty()) this else Menu(extra, words, !expanded)
    }

    fun menu(before: String, after: String, atStart: Boolean, original: List<String>): Menu {
        val base = Menu(original)
        if (after.isNotEmpty() || before.isEmpty() || original.size > 3) return base
        var end = before.length
        if (before.last() == ' ') end--
        if (end == 0 || !letter(before[end - 1])) return base
        // Work backwards over at most four whole words. Never use a clipped word or
        // the end of a URL, identifier, contraction, number or hyphenated compound.
        var i = end
        var best: String? = null
        for (n in 1..4) {
            val stop = i
            while (i > 0 && letter(before[i - 1])) i--
            if (i == stop || stop - i > 22) break
            if (i == 0 && !atStart) break
            if (i > 0 && before[i - 1] !in " \t\r\n(\"“‘[") break
            val key = before.substring(i, end).lowercase(Locale.ROOT)
            index[key]?.let { best = it }
            if (i < 2 || before[i - 1] != ' ') break
            i--
        }
        val row = best ?: return base
        val extra = mutableListOf<String>()
        val spellings = mutableListOf<String>()
        for (word in row.substring(2).split('\t')) {
            // Do not change a learned spelling or show both variants side by side.
            // Explicitly opening More may reveal a title-cased or mixed-case form.
            if (word in original) continue
            if (original.none { it.equals(word, ignoreCase = true) }) {
                extra.add(word)
            } else if (word.any { it in 'A'..'Z' }) {
                spellings.add(word)
            }
        }
        if (extra.isEmpty() && spellings.isEmpty()) return base
        val free = 3 - original.size
        return Menu(original + extra.take(free), extra.drop(free) + spellings)
    }

    private fun letter(c: Char) = c in 'a'..'z' || c in 'A'..'Z'
}
