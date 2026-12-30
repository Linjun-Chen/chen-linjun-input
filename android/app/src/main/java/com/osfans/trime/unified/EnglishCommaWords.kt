// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import java.io.BufferedReader
import java.io.IOException
import java.util.Locale

/** Look up one complete English clause. No user text or prior choices enter the table. */
internal class EnglishCommaWords(open: () -> BufferedReader) {
    private val table: Map<String, List<String>> by lazy {
        try {
            open().useLines { rows ->
                rows.map { it.split('\t') }.filter { it.size in 2..4 }.associate { it.first() to it.drop(1) }
            }
        } catch (_: IOException) {
            emptyMap()
        }
    }

    fun fill(
        before: String,
        after: String,
        atStart: Boolean,
        usingModel: Boolean,
        original: EnglishPhraseHints.Menu,
    ): EnglishPhraseHints.Menu {
        if (usingModel || original.expanded || original.words.isNotEmpty() || original.extra.isNotEmpty() ||
            after.isNotEmpty() || before.length !in 4..96 || !before.endsWith(", ")
        ) return original
        val prefix = before.dropLast(2)
        if (prefix.any { it !in 'a'..'z' && it !in 'A'..'Z' && it !in " ',.!?-" } ||
            "  " in prefix || embedded.containsMatchIn(prefix)
        ) return original
        val offset = prefix.indexOfLast { it in ".!?" } + 1
        if (offset == 0 && !atStart) return original
        val clause = if (offset == 0) prefix else prefix.drop(offset + 1)
        if (!words.matches(clause)) return original
        val last = clause.substringAfterLast(' ')
        if (last != "I" && last.none { it in 'a'..'z' }) return original
        val parts = clause.lowercase(Locale.ROOT).split(' ')
        val a = parts.first()
        val b = parts.last()
        val keys = buildList {
            if (parts.size == 1) add(",^$a$")
            if (parts.size > 1) {
                add(",=" + parts[parts.lastIndex - 1] + " $b")
                add(",^$a $b")
                if (parts.size > 2) add(",^$a " + parts[1] + "+")
                add(",^$a")
            }
            add(",=$b")
        }
        val choices = keys.firstNotNullOfOrNull { table[it] } ?: return original
        return EnglishPhraseHints.Menu(choices)
    }

    private companion object {
        val words = Regex("[A-Za-z]+(?:'[a-z]+)?(?: [A-Za-z]+(?:'[a-z]+)?)*")
        val embedded = Regex("[,.!?](?! )")
    }
}
