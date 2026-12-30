// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import java.util.Locale

/** Fixed starter words only. Do not copy text or remember subjects between updates. */
internal object EnglishSentenceStart {
    private val clause = Regex("[A-Za-z]+(?:'[a-z]+)?(?:,? [A-Za-z]+(?:'[a-z]+)?)+")
    private val embedded = Regex("[,.!?](?! )")
    private val shortForms = (
        "mr mrs ms mx dr prof sr jr st mt rev hon gen lt col sgt capt etc fig no vol vs inc ltd co corp " +
            "jan feb mar apr jun jul aug sep sept oct nov dec e g i a gov assoc rd ave dept est pp min max " +
            "approx misc sec ed ft oz lb adm apt dist int univ adj tel ext mgr dir eng ca acct"
    ).split(' ').toSet()

    fun fill(
        before: String,
        after: String,
        atStart: Boolean,
        usingModel: Boolean,
        original: EnglishPhraseHints.Menu,
    ): EnglishPhraseHints.Menu {
        if (usingModel || original.expanded || original.words.isNotEmpty() || original.extra.isNotEmpty() ||
            after.isNotEmpty() || before.length !in 5..96 || before.last() != ' '
        ) return original
        val mark = before[before.length - 2]
        if (mark !in ".!?") return original
        val prefix = before.dropLast(2)
        if (prefix.any { it !in 'a'..'z' && it !in 'A'..'Z' && it !in " ',.!?-" } ||
            "  " in prefix || embedded.containsMatchIn(prefix)
        ) return original
        val boundary = prefix.indexOfLast { it in ".!?" }
        if (boundary < 0 && !atStart) return original
        val text = if (boundary < 0) prefix else prefix.drop(boundary + 2)
        if (text.firstOrNull()?.isUpperCase() != true || !clause.matches(text)) return original
        val parts = text.replace(",", "").split(' ')
        if (parts.any { it != "I" && it.none { ch -> ch in 'a'..'z' } }) return original
        val words = parts.map { it.lowercase(Locale.ROOT) }
        if (mark == '.' && (words.last().length < 2 || words.last() in shortForms)) return original
        return EnglishPhraseHints.Menu(suggest(words, mark))
    }

    private fun suggest(words: List<String>, mark: Char): List<String> {
        if (mark == '?') return listOf("I", "What", "Do")
        val first = words.first().substringBefore('\'')
        if (first == "good" && words[1] in listOf("morning", "afternoon", "evening") ||
            first in listOf("hi", "hello", "hey", "welcome")
        ) return listOf("How", "I", "Can")
        if (first in listOf("thank", "thanks")) return listOf("I", "Have", "Can")
        if (first in listOf("yes", "yeah", "okay", "ok", "great", "sure", "well", "oh"))
            return listOf("I", "What", "Thank")
        if (first in listOf("no", "that", "sounds") && words.size <= 6) return listOf("Thank", "I", "What")
        return when {
            first in listOf("he", "she", "they", "we") -> listOf(first.replaceFirstChar { it.uppercaseChar() }, "The", "It")
            first == "it" -> listOf("It", "The", "This")
            first in listOf("i", "my", "please") || "you" in words -> listOf("I", "Can", "What")
            first == "his" -> listOf("He", "The", "It")
            first == "her" -> listOf("She", "The", "It")
            first == "their" -> listOf("They", "The", "It")
            "he" in words -> listOf("He", "The", "It")
            "she" in words -> listOf("She", "The", "It")
            "they" in words -> listOf("They", "The", "It")
            "i" in words -> listOf("I", "The", "It")
            else -> listOf("The", "It", "This")
        }
    }
}
