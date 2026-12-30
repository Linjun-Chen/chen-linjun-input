// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** Read the bundled table as data, only while the word finder is open. */
internal class ReadingTip private constructor(
    private val groups: Map<String, String>,
    private val endings: Map<Char, String>,
) {
    data class Choice(val keys: String, val index: Int, val syllable: String, val full: String)

    companion object {
        private val mapping = Regex("""\["([a-z]+)"\]="([a-zA-Z0-9])"""")
        fun read(lines: Sequence<String>): ReadingTip {
            val groups = mutableMapOf<String, String>()
            val endings = mutableMapOf<Char, String>()
            for (line in lines) when {
                line.startsWith("tails={") -> for (match in mapping.findAll(line)) {
                    val (_, tail, id) = match.groupValues
                    require(endings.put(id.single(), tail) == null)
                }
                line.startsWith("[\"") -> {
                    require(line.length > 9 && line.startsWith("\"]=\"|", 4) && line.endsWith("|\","))
                    require(groups.put(line.substring(2, 4), line.substring(8, line.length - 2)) == null)
                }
            }
            require(groups.isNotEmpty() && endings.isNotEmpty())
            return ReadingTip(groups, endings)
        }
    }

    fun tip(word: MixedWordBook.Row, book: ChineseTermBook): Choice? {
        val key = word.keys
        if (!word.hanOnly || key.length !in 3..4 || word.text.length != key.length || key.any { it !in 'a'..'z' }) return null
        val group = groups[key.take(2)] ?: return null
        val token = "|" + key.drop(2) + "="
        val start = group.indexOf(token)
        if (start < 0) return null
        val from = start + token.length
        val to = group.indexOf('|', from)
        if (to <= from || (to - from) % 6 != 0) return null
        // Reference numbers belong to this exact group. Mixed words, saved
        // shortcuts and idioms from the other table must not inherit its tip.
        val number = book.search(key).indexOfFirst { it.text == word.text } + 1
        if (number !in 1..7) return null
        for (p in from until to step 6) {
            if (group[p + 4].digitToIntOrNull() != number) continue
            val hint = group[p + 5].digitToIntOrNull() ?: return null
            if (key.length == 3) {
                if (group[p + 3] != '!' || hint !in 1..3) return null
            } else if (hint !in 1..8) return null
            val index = (hint - 1) % 4
            val sounds = key.indices.map { i -> key[i] + (endings[group[p + i]] ?: return null) }
            val keys = buildString {
                for ((i, sound) in sounds.withIndex()) {
                    when {
                        i == index -> append(sound)
                        hint > 4 && sound.take(2) in listOf("zh", "ch", "sh") -> append(sound.take(2))
                        else -> append(sound.first())
                    }
                }
            }
            if (key.length == 3 && (keys.length !in 5..8 || keys.none { it in "aeiouv" })) return null
            if (keys.length in 5..12) return Choice(keys, index, sounds[index], sounds.joinToString(" "))
        }
        return null
    }
}
