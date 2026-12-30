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

    /** Optional third hint. No cache, no editor request, no learning and no change to the model path. */
    fun forThisMessage(
        before: String,
        after: String,
        atStart: Boolean,
        original: EnglishPhraseHints.Menu,
    ): EnglishPhraseHints.Menu {
        if (after.isNotEmpty() || original.expanded || original.extra.isNotEmpty() ||
            original.words.size !in 2..3 || before.length > 98
        ) return original
        // 94 content characters fit into every 96-character window even after two spaces.
        val end = before.trimEnd(' ').length
        if (before.length - end > 2 || end < 9) return original
        val start = (end - 94).coerceAtLeast(0)
        val slice = before.substring(start, end)
        if (slice.any { it !in 'A'..'Z' && it !in 'a'..'z' && it !in " ',.!?-" }) return original
        val words = slice.split(' ')
        val first = if (start == 0 && atStart) 0 else 1
        val last = words.lastIndex
        val subject = words[last].lowercase(Locale.ROOT)
        if (!plain(subject) || subject.length > 22) return original
        for (i in last - 2 downTo first) {
            if (!words[i].equals(subject, true)) continue
            // A short word like "a" needs a second matching word, e.g. "book a".
            if (subject.length < 4 && (i <= first || last - i < 3 ||
                    !plain(words[i - 1].lowercase(Locale.ROOT)) ||
                    !words[i - 1].equals(words[last - 1], true))
            ) return original
            val next = words[i + 1].trimEnd(',', '.', '!', '?')
            // Both the lowercase word and this exact pair must occur in the shipped dictionary.
            if (next.length !in 3..22 || !plain(next) || next == subject ||
                next !in predictions || "$subject $next" !in predictions ||
                original.words.any { it.equals(next, true) }
            ) return original
            return EnglishPhraseHints.Menu(original.words.take(2) + next, original.words.drop(2))
        }
        return original
    }

    private fun plain(word: String) = word.isNotEmpty() && word.all { it in 'a'..'z' }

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
        // An inferred boundary is weaker than an actual start of the editor.
        // Rank the original options first. A supported singular continuation may use the last slot.
        if (words.size > 1 && tokens.size <= 2 && first == 0 &&
            afterSentence(before, before.length - suffix.value.length, atStart)
        ) {
            val opener = predictions["^ " + tokens.joinToString(" ")]?.substringBefore('\t')?.let(::display)
            val ordered = if (opener != null && words.indexOf(opener) > 0)
                listOf(opener) + words.filterNot { it == opener }
            else words
            val cue = if (tokens.size == 1 && after.isEmpty())
                priorTense(before, before.length - suffix.value.length, tokens.first(), atStart)
            else null
            val ranked = if (cue != null && ordered.indexOf(cue) > 0)
                listOf(cue) + ordered.filterNot { it == cue }
            else ordered
            if (cue == null) return Lookup(ranked, longContext)
            val end = before.length - suffix.value.length
            val wordsAfterCue = sentenceThird(before, end, tokens.first(), cue, ranked)
            return Lookup(wordsAfterCue, longContext)
        }
        return Lookup(words, longContext)
    }

    // Leave the first two choices untouched. A common two-word prefix in the local table
    // also lets the user take another suggestion after choosing the third word.
    private fun sentenceThird(
        before: String,
        start: Int,
        subject: String,
        cue: String,
        ranked: List<String>,
    ): List<String> {
        if (ranked.size != 3 || cue != ranked.first()) return ranked
        val replaceable = when (subject) {
            "he" -> "didn't"
            "it" -> "would"
            "she" -> if (cue == "is") "said" else return ranked
            else -> return ranked
        }
        if (ranked.last() != replaceable) return ranked
        var stop = start - 1
        while (stop >= 0 && before[stop] in " \t") stop--
        if (stop < 0 || before[stop] != '.') return ranked
        val tail = when (cue) {
            "is" -> "has"
            "was" -> "also"
            else -> return ranked
        }
        if (tail in ranked || predictions["$subject $tail"].isNullOrBlank()) return ranked
        return listOf(ranked[0], ranked[1], tail)
    }

    // Read only the preceding complete English clause and retain no editor text.
    private fun priorTense(before: String, start: Int, subject: String, atStart: Boolean): String? {
        val plural = subject == "they"
        if (!plural && subject != "he" && subject != "she" && subject != "it") return null
        if (before.substring(start).trimEnd() != subject.replaceFirstChar { it.uppercaseChar() }) return null
        val left = before.substring(maxOf(0, start - 96), start)
        val sentence = left.trimEnd(' ', '\t')
        if (sentence.length < 3 || sentence.last() !in ".!?") return null
        val stop = sentence.length - 1
        var i = stop - 1
        while (i >= 0 && sentence[i] !in ".!?\n\r") {
            val c = sentence[i]
            if (c !in 'a'..'z' && c !in 'A'..'Z' && c !in " \t,'’") return null
            i--
        }
        if (i < 0 && (!atStart || start > 96)) return null
        if (i >= 0 && !sentence[i + 1].isWhitespace() && sentence[i] !in "\r\n") return null
        val clause = sentence.substring(i + 1, stop).trim()
        if (clause.isEmpty() || clause.first() !in 'A'..'Z') return null
        val tokens = clause.lowercase(Locale.ROOT).replace('’', '\'').split(CLAUSE_SPACE)
        // Very short reactions and isolated questions need not share a topic.
        if (tokens.size < 4 || tokens.any { it in TIME_SHIFT }) return null
        var present = false
        var past = false
        for (token in tokens) {
            if (token in PRESENT) present = true
            if (token in PAST) past = true
            if (present && past) return null
        }
        return when {
            present -> if (plural) "are" else "is"
            past && !plural -> "was"
            // With "they", keep the prior narrative verb order on a past cue.
            else -> null
        }
    }

    // Only short, capitalized openings have no interaction with the optional long-context model.
    // Locate the suffix from the right. Lowercasing the preceding sentence can change its length.
    private fun afterSentence(before: String, start: Int, atStart: Boolean): Boolean {
        if (start !in 1 until before.length || before[start] !in 'A'..'Z') return false
        var i = start
        while (i > 0 && before[i - 1] in "\"“‘(") i--
        val open = i
        while (i > 0 && before[i - 1] in " \t\r\n") i--
        if (i == open) return false
        while (i > 0 && before[i - 1] in "\"”’)]") i--
        if (i < 2) return false
        i--
        val stop = before[i]
        if (stop !in ".!?" || !before[i - 1].isLetter()) return false
        val end = i
        while (i > 0 && before[i - 1].isLetter()) i--
        if (i == 0 && !atStart) return false
        if (i > 0 && before[i - 1] !in " \t\r\n\"“‘(") return false
        return stop != '.' || (end - i >= 2 && before.substring(i, end).lowercase(Locale.ROOT) !in ABBREVIATIONS)
    }

    companion object {
        private val CLAUSE_SPACE = Regex("[ \\t,]+")
        private val PRESENT = setOf("am", "is", "are", "isn't", "aren't", "do", "does", "don't", "doesn't", "has", "have", "hasn't", "haven't")
        private val PAST = setOf("was", "were", "wasn't", "weren't", "had", "hadn't", "did", "didn't")
        private val TIME_SHIFT = setOf("now", "then", "yesterday", "today", "tomorrow", "previously", "formerly", "will", "would", "could", "might", "should")
        private val ABBREVIATIONS = setOf(
            "mr", "mrs", "ms", "dr", "prof", "sr", "jr", "st", "mt", "rev", "hon", "gen", "lt",
            "col", "sgt", "capt", "etc", "fig", "no", "vol", "vs", "inc", "ltd", "co", "corp",
            "jan", "feb", "mar", "apr", "jun", "jul", "aug", "sep", "sept", "oct", "nov", "dec",
        )

        private fun display(word: String) =
            if (word == "i" || word.startsWith("i'")) "I" + word.drop(1) else word

        private const val TOKEN = "[a-z]+(?:'[a-z]+)?"
        private val OPENING = Regex("[ \\t\"“‘(]*")
        private val SPACE = Regex("[ \t]+")
        private val END_WORDS = Regex("(?<![\\p{L}\\p{N}'@./_-])((?:$TOKEN[ \t]+){0,3}$TOKEN)[ \t]*\\z")
    }
}
