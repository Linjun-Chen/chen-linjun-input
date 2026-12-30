// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** An optional way to spell a mixed name. This never creates entries or takes over a typed shortcut. */
internal class MixedShortcut(used: Set<String>) {
    private val taken = used.mapTo(HashSet()) { it.lowercase(java.util.Locale.ROOT) }

    fun keepEnglish(raw: String, entered: String, first: Map<Char, Char>, ready: Boolean, blocked: Boolean): String? {
        if (!ready || blocked || entered.isNotBlank() || raw.length > 128) return null
        val text = PhraseTools.missingWord(raw, false) ?: return null
        var chinese = false
        var lastLatin = false
        var longer = false
        val key = StringBuilder()
        for ((index, c) in text.withIndex()) {
            val latin = c in 'a'..'z' || c in 'A'..'Z'
            when {
                latin -> {
                    if (lastLatin) longer = true
                    key.append(c.lowercaseChar())
                }
                c in '一'..'鿿' -> {
                    chinese = true
                    key.append(WordReadings.at(text, index, first) ?: return null)
                }
                c !in " -·，。！？、,!?." -> return null
            }
            if (key.length > 16) return null
            lastLatin = latin
        }
        if (!chinese || !longer) return null
        return BilingualWords.reading(text, key.toString()).takeIf {
            PhraseTools.validNewShortcut(it) && it !in taken && !PhraseTools.isCalendar(it)
        }
    }
}
