// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.text.InputType
import android.view.inputmethod.EditorInfo

// Only the public single-character table is cached. User content stays with the editor.
internal object PhraseTools {
    data class Starter(val text: String, val code: String)
    fun starters(english: Boolean) = if (english) listOf(
        Starter("I'm on my way.", "omw"), Starter("Thanks, got it!", "tgi"), Starter("I'll get back to you soon.", "gbty")
    ) else listOf(
        Starter("我马上到。", "wmsd"), Starter("收到，谢谢！", "sdxx"), Starter("现在不方便，晚点回复你。", "wdhf")
    )

    fun canShow(type: Int, flags: Int, privateMode: Boolean, password: Boolean, sameEditor: Boolean): Boolean =
        sameEditor && !privateMode && !password && (type and InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT &&
            (flags and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) == 0 && when (type and InputType.TYPE_MASK_VARIATION) {
                InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD -> false
                else -> true
            }

    fun initials(lines: Sequence<String>): Map<Char, Char> {
        val map = HashMap<Char, Char>()
        val weight = HashMap<Char, Int>()
        for (line in lines) {
            if (line.length < 3 || line[0] !in '一'..'鿿' || line[1] != '\t' || line[2] !in 'a'..'z') continue
            val start = line.indexOf('\t', 2)
            val value = if (start < 0) 0 else line.substring(start + 1).toIntOrNull() ?: 0
            val previous = weight[line[0]]
            if (previous == null || value > previous) {
                weight[line[0]] = value
                map[line[0]] = line[2]
            }
        }
        return map
    }

    // Built-in full-Pinyin shortcuts. A warning is never a ban or an automatic rename.
    private val calendar = setOf("sj", "rq", "xq", "dt", "ts", "rqzh", "rqen", "nl")

    fun isCalendar(code: String) = code.lowercase(java.util.Locale.ROOT) in calendar

    // Share the same safe default across the dictionary, the reply editor and batch import.
    // Only new suggestions pass through this function. Saved and typed shortcuts remain literal.
    fun suggestedStem(stem: String): String = if (isCalendar(stem)) "w$stem" else stem

    // Earlier suggestions used the first free letter after a reserved code. They may also
    // describe part of a Chinese word. Show a review hint, never block a deliberate spelling.
    fun possibleTail(code: String, text: String): Boolean {
        if (!code.endsWith('a', ignoreCase = true) || !isCalendar(code.dropLast(1))) return false
        val value = text.trim()
        if (value.isEmpty() || value.equals(code, ignoreCase = true)) return false
        return value.any { it in '\u3400'..'\u9fff' } || wordStem(value, emptyMap()).equals(code.dropLast(1), true)
    }

    fun needsReview(entry: PersonalPhrases.Entry, shared: Set<String>): Boolean =
        needsReview(entry.code, shared) || possibleTail(entry.code, entry.text)

    fun sharedCodes(entries: List<PersonalPhrases.Entry>): Set<String> =
        entries.asSequence().map { it.code.lowercase(java.util.Locale.ROOT) }
            .filter { it.isNotEmpty() }.groupingBy { it }.eachCount().filterValues { it > 1 }.keys

    fun needsReview(code: String, shared: Set<String>): Boolean =
        code.isNotBlank() && (isCalendar(code) || code.lowercase(java.util.Locale.ROOT) in shared)

    // A search is never saved by itself. Reject unsupported text instead of silently shortening it.
    fun missingWord(raw: String, blocked: Boolean): String? {
        if (blocked || raw.any { Character.isISOControl(it.code) || Character.getType(it) == Character.FORMAT.toInt() }) return null
        val word = raw.trim()
        if (word.isEmpty() || word.length > 128 || word.startsWith('#') ||
            !word.any { it.isLetter() } || word.contains("://") || '@' in word) return null
        return word
    }

    fun wordLetters(text: String, first: Map<Char, Char>, used: Set<String>): String =
        available(suggestedStem(wordStem(text, first)), used)

    internal fun wordStem(text: String, first: Map<Char, Char>): String {
        val word = text.trim()
        val stem = if (word.matches(Regex("[a-zA-Z]{2,}"))) {
            val capitals = word.filter { it in 'A'..'Z' }
            val start = if (capitals.length in 2..5 && word.any { it in 'a'..'z' }) capitals
                else word.take(if (word.length <= 5) word.length else 3)
            start.lowercase(java.util.Locale.ROOT)
        } else return phraseStem(word, first)
        return stem
    }

    fun suggest(text: String, first: Map<Char, Char>, used: Set<String>): String =
        available(suggestedStem(phraseStem(text, first)), used)

    private fun phraseStem(text: String, first: Map<Char, Char>): String {
        val out = StringBuilder()
        var inWord = false
        for ((index, c) in text.withIndex()) {
            if (out.length >= 6) break
            val latin = c in 'a'..'z' || c in 'A'..'Z'
            if (latin && !inWord) out.append(c.lowercaseChar())
            if (!latin) WordReadings.at(text, index, first)?.let { out.append(it) }
            inWord = latin
        }
        val stem = out.toString().takeIf { it.length >= 2 } ?: "kj"
        return stem
    }

    internal fun available(stem: String, used: Set<String>): String {
        val taken = used.mapTo(mutableSetOf()) { it.lowercase(java.util.Locale.ROOT) }
        if (stem !in taken && !isCalendar(stem)) return stem
        // Base 26 keeps suggestions typeable without switching to a number pad.
        for (index in 0..(taken.size + calendar.size)) {
            var n = index
            var suffix = ""
            do {
                suffix = ('a' + n % 26) + suffix
                n = n / 26 - 1
            } while (n >= 0)
            if (stem + suffix !in taken && !isCalendar(stem + suffix)) return stem + suffix
        }
        return ""
    }

    fun recent(entries: List<PersonalPhrases.Entry>) =
        entries.asReversed().distinctBy { it.text }

    data class Batch(val newEntries: List<PersonalPhrases.Entry>, val repeated: Int, val invalidLine: Int?, val remaining: Int, val conflict: Boolean = false) {
        val fits get() = invalidLine == null && newEntries.isNotEmpty() && newEntries.size <= remaining
    }

    fun pasted(source: String, current: List<PersonalPhrases.Entry>): Batch {
        val seen = current.mapTo(HashSet()) { it.text.trim() }
        val additions = ArrayList<PersonalPhrases.Entry>()
        val left = PersonalPhrases.LIMIT - current.size
        var skipped = 0
        for ((index, raw) in source.removePrefix("\uFEFF").lineSequence().withIndex()) {
            val phrase = raw.trim()
            if (phrase.isEmpty()) continue
            if (phrase.length > 128 || phrase.startsWith('#') || raw.any { Character.isISOControl(it.code) }) {
                return Batch(emptyList(), skipped, index + 1, left)
            }
            if (seen.add(phrase)) additions += PersonalPhrases.Entry(phrase, "", 10) else skipped++
        }
        return Batch(additions, skipped, null, left)
    }

    // Plain English replies are never interpreted as shortcuts.
    fun withLetters(source: String, current: List<PersonalPhrases.Entry>): Batch {
        val seen = current.mapTo(HashSet()) { it.text.trim() to it.code.lowercase(java.util.Locale.ROOT) }
        val codes = current.mapTo(HashSet()) { it.code.lowercase(java.util.Locale.ROOT) }
        val additions = ArrayList<PersonalPhrases.Entry>()
        val left = PersonalPhrases.LIMIT - current.size
        var skipped = 0
        for ((index, raw) in source.removePrefix("\uFEFF").lineSequence().withIndex()) {
            if (raw.isBlank()) continue
            val line = raw.trim()
            val at = line.indexOfFirst { it == ' ' || it == '　' || it == '\t' }
            fun invalid(conflict: Boolean = false) = Batch(emptyList(), skipped, index + 1, left, conflict)
            if (at !in 1..64) return invalid()
            val code = shortcut(line.substring(0, at), null)
            val text = line.substring(at + 1).trim()
            if (code.any { it !in 'a'..'z' } || text.isEmpty() || text.length > 128 ||
                text.startsWith('#') || text.any { Character.isISOControl(it.code) }) return invalid()
            if (!seen.add(text to code)) {
                skipped++
                continue
            }
            if (!codes.add(code)) return invalid(true)
            additions += PersonalPhrases.Entry(text, code, 10)
        }
        return Batch(additions, skipped, null, left)
    }

    // Keep existing shortcuts byte-for-byte. Accept the Shift key for new ones.
    fun shortcut(raw: String, previous: String?): String {
        val code = raw.trim()
        return if (code == previous || code.any { it !in 'A'..'Z' && it !in 'a'..'z' }) code
        else code.lowercase(java.util.Locale.ROOT)
    }

    fun validNewShortcut(code: String) = code.length in 1..64 && code.all { it in 'a'..'z' }

    fun problem(text: String, code: String, weight: Int?, old: PersonalPhrases.Entry?,
                entries: List<PersonalPhrases.Entry>): Issue? = when {
        text.isBlank() -> Issue.EMPTY
        text.length > 128 || text.startsWith('#') || text.any { Character.isISOControl(it.code) } -> Issue.TEXT
        code.isNotEmpty() && code != old?.code && !validNewShortcut(code) -> Issue.CODE
        weight == null || weight !in 1..100 -> Issue.WEIGHT
        entries.any { it != old && it.text == text && it.code == code } -> Issue.DUPLICATE
        old == null && entries.size >= PersonalPhrases.LIMIT -> Issue.LIMIT
        else -> null
    }
    enum class Issue { EMPTY, TEXT, CODE, WEIGHT, DUPLICATE, LIMIT }
}
