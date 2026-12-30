// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import java.io.BufferedReader
import java.io.IOException
import java.util.Locale

/** Only fills a blank next-word strip after Space. Never replaces an existing choice. */
internal class EnglishFinishedWords(open: () -> BufferedReader) {
    // Keep this small second table off the startup path. This runs on the existing IO dispatcher.
    private val table: Map<String, String> by lazy {
        try {
            open().useLines { rows ->
                rows.filter { it.indexOf('\t') > 0 }.associate {
                    it.substringBefore('\t') to it.substringAfter('\t')
                }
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
            after.isNotEmpty() || before.length !in 5..EnglishEditorWindow.REQUEST_BEFORE || before.last() != ' '
        ) return original
        var end = before.lastIndex
        if (before[end - 1] == ' ') end--
        var start = end
        while (start > 0 && before[start - 1] in 'a'..'z') start--
        if (start > 0 && before[start - 1] in 'A'..'Z') start--
        if (end - start !in 4..20 || (start == 0 && !atStart) ||
            (start > 0 && before[start - 1] != ' ')
        ) return original
        // Skip addresses, code, numeric fragments and a pasted line break.
        if (before.any { it !in 'a'..'z' && it !in 'A'..'Z' && it !in " ',.!?-" }) return original
        val key = before.substring(start, end).lowercase(Locale.ROOT)
        val choices = table[key] ?: return original
        return EnglishPhraseHints.Menu(choices.split('\t'))
    }
}
