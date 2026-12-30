// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import java.util.Locale

/** Work on a copy of the user's lines only after an explicit request. No side effects. */
internal object DraftShortcuts {
    private val library by lazy { ReplyTopics.catalog.associate { it.text to it.letters } }
    private val group = Regex("[a-zA-Z]{0,4}")

    fun validStart(raw: String): Boolean = group.matches(raw.trim())

    fun prepare(text: String, saved: List<PersonalPhrases.Entry>, first: Map<Char, Char>, blocked: Boolean): String? =
        prepareWithStart(text, saved, first, blocked, "")

    fun prepareWithStart(text: String, saved: List<PersonalPhrases.Entry>, first: Map<Char, Char>,
                         blocked: Boolean, start: String): String? {
        if (blocked || !validStart(start)) return null
        val prefix = start.trim().lowercase(Locale.ROOT)
        if (text.length > 300_000 || first.isEmpty()) return null
        val plain = PhraseTools.pasted(text, saved)
        if (!plain.fits) return null
        val used = saved.mapTo(HashSet()) { it.code.lowercase(Locale.ROOT) }
        // Never spend the same prefix search twice. This keeps even 2,000 similar lines responsive.
        val next = HashMap<String, Int>()
        fun reserve(stem: String): String {
            var at = next[stem] ?: 0
            while (true) {
                var index = at++
                var tail = ""
                while (index > 0) {
                    index--
                    tail = ('a' + index % 26) + tail
                    index /= 26
                }
                val candidate = stem + tail
                if (!PhraseTools.isCalendar(candidate) && used.add(candidate)) {
                    next[stem] = at
                    return candidate
                }
            }
        }
        val lines = plain.newEntries.joinToString("\n") { row ->
            val word = row.text
            val stem = library[word] ?: PhraseTools.wordStem(word, first)
            // Leave date/time keys intact. Appending 'a' can keep the original calendar
            // prefix active while a different word is being typed.
            val safe = if (prefix.isEmpty()) PhraseTools.suggestedStem(stem) else prefix + stem
            reserve(safe) + " " + word
        }
        // Use exactly the same parser as a handwritten list. Never shorten a message.
        val check = PhraseTools.withLetters(lines, saved)
        if (!check.fits || check.newEntries.map { it.text } != plain.newEntries.map { it.text }) return null
        return lines
    }

    fun canOpen(before: String, now: String, blocked: Boolean, visible: Boolean): Boolean =
        !blocked && visible && before == now

    fun confirm(original: List<PersonalPhrases.Entry>, current: List<PersonalPhrases.Entry>, draft: String,
                shown: PhraseTools.Batch, blocked: Boolean): List<PersonalPhrases.Entry> {
        require(!blocked && original == current)
        val actual = PhraseTools.withLetters(draft, current)
        require(actual == shown && actual.fits)
        return current + actual.newEntries
    }
}
