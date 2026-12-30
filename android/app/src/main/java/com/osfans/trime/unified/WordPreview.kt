// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** The recommended letters never replace a manual choice. They are committed only on Save. */
internal class WordPreview(saved: List<PersonalPhrases.Entry>) {
    private val used = saved.mapTo(hashSetOf()) { it.code.lowercase(java.util.Locale.ROOT) }
    private val known = saved.filter { it.code.isNotEmpty() }.associateBy { it.text }

    fun letters(
        text: String,
        entered: String,
        first: Map<Char, Char>,
        ready: Boolean,
        blocked: Boolean
    ): String {
        val word = PhraseTools.missingWord(text, blocked) ?: return ""
        if (entered.isNotBlank()) return PhraseTools.shortcut(entered, null)
        val existing = known[word]
        if (existing != null) return existing.code
        if (!ready) return ""
        val proposed = PhraseTools.wordLetters(word, first, used)
        return proposed.takeIf { it.matches(Regex("[a-z]{1,64}")) && !PhraseTools.isCalendar(it) && it !in used }.orEmpty()
    }

    fun isSaved(word: String, letters: String): Boolean =
        letters.isNotBlank() && known[word.trim()]?.code == letters
}
