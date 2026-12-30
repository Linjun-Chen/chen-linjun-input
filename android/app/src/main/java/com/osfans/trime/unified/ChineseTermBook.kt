// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** Search the keyboard's own public strings. Never load a user file or execute Lua.
 * Hold one compact string per group only while the finder is open.
 */
internal class ChineseTermBook private constructor(private val groups: Map<String, String>) {
    companion object {
        private val prefix = Regex("""\["([a-z]{2})"\]="\|([a-z一-鿿=~|]+)\|",""")
        fun read(lines: Sequence<String>): ChineseTermBook {
            val groups = linkedMapOf<String, String>()
            for (line in lines) {
                if (line.startsWith("--") || line == "return {" || line == "}") continue
                val found = requireNotNull(prefix.matchEntire(line))
                val key = found.groupValues[1]
                require(groups.put(key, "|" + found.groupValues[2] + "|") == null)
            }
            require(groups.isNotEmpty())
            return ChineseTermBook(groups)
        }
    }

    fun search(raw: String): List<MixedWordBook.Row> {
        val q = buildString {
            for (c in raw) when (c) {
                in 'Ａ'..'Ｚ' -> append('a' + (c - 'Ａ'))
                in 'ａ'..'ｚ' -> append('a' + (c - 'ａ'))
                else -> if (!c.isWhitespace()) append(c.lowercaseChar())
            }
        }
        if (q.length !in 2..10) return emptyList()
        fun row(w: String, key: String): MixedWordBook.Row {
            require(w.length == key.length && w.all { it in '一'..'鿿' } && key.all { it in 'a'..'z' })
            return MixedWordBook.Row(w, key, "", "")
        }
        if (q.length >= 3 && q.all { it in 'a'..'z' }) {
            val group = groups[q.take(2)] ?: return emptyList()
            val key = "|" + q.drop(2) + "="
            val start = group.indexOf(key)
            if (start < 0) return emptyList()
            val end = group.indexOf('|', start + 1)
            return group.substring(start + key.length, end).split('~').map { row(it, q) }
        }
        if (q.any { it !in '一'..'鿿' }) return emptyList()
        // Two remembered fragments, in order. Keep existing exact and contiguous matches.
        // Include additional matches only when there are at least three Han characters.
        val parts = if (q.length >= 3 && raw.any { it.isWhitespace() })
            raw.trim().split(Regex("""[\s\p{Z}]+""")).filter { it.isNotEmpty() }
        else emptyList()
        val gaps = parts.size > 1 && parts.joinToString("") == q
        val probe = if (gaps) parts.maxBy { it.length } else q
        fun ordered(word: String): Boolean {
            var cursor = 0
            for (part in parts) {
                val at = word.indexOf(part, cursor)
                if (at < 0) return false
                cursor = at + part.length
            }
            return true
        }
        val beginFragments = mutableListOf<MixedWordBook.Row>()
        val middleFragments = mutableListOf<MixedWordBook.Row>()
        val exact = mutableListOf<MixedWordBook.Row>()
        val starts = mutableListOf<MixedWordBook.Row>()
        val more = mutableListOf<MixedWordBook.Row>()
        for ((head, group) in groups) {
            var offset = group.indexOf(probe)
            while (offset >= 0) {
                val left = group.lastIndexOf('|', offset)
                val right = group.indexOf('|', offset)
                val eq = group.indexOf('=', left + 1)
                require(eq in (left + 2) until offset && right > offset)
                val code = head + group.substring(left + 1, eq)
                for (word in group.substring(eq + 1, right).split('~')) {
                    when {
                        word == q -> exact.add(row(word, code))
                        word.startsWith(q) -> starts.add(row(word, code))
                        q in word -> more.add(row(word, code))
                        gaps && ordered(word) -> {
                            val bucket = if (word.startsWith(parts.first())) beginFragments else middleFragments
                            bucket.add(row(word, code))
                        }
                    }
                }
                offset = group.indexOf(probe, right + 1)
            }
        }
        val head = starts.sortedBy { it.text.length }
        val rest = more.sortedBy { it.text.length }
        if (!gaps) return exact + head + rest
        return exact + head + beginFragments.sortedBy { it.text.length } +
            rest + middleFragments.sortedBy { it.text.length }
    }
}
