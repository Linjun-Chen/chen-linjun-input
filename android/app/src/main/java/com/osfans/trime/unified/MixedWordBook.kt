// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** The bundled word finder never reads the current editor, clipboard or history. */
internal class MixedWordBook private constructor(private val all: List<Row>) {
    data class Row(val text: String, val keys: String, val full: String, val fly: String) {
        val spaced: String
            get() = buildString {
                for (i in text.indices) {
                    val c = text[i]
                    if (i > 0) {
                        val p = text[i - 1]
                        if ((p.latin() && c in '一'..'鿿') || (p in '一'..'鿿' && c.latin())) append(' ')
                    }
                    append(c)
                }
            }

        private fun Char.latin() = this in 'a'..'z' || this in 'A'..'Z'
        val hanOnly get() = text.isNotEmpty() && text.all { it in '一'..'鿿' } && keys.length == text.length
        fun steps() = if (hanOnly) text.zip(keys).joinToString("   ") { it.first.toString() + " " + it.second } else ""
        internal val folded = fold(text)
        internal val chinese = folded.filter { it in '一'..'鿿' }
        fun keysFor(xiaohe: Boolean) = if (xiaohe) fly.ifEmpty { keys } else full.ifEmpty { keys }
    }

    /** This search is local to the dialog. Page changes reuse the same results. */
    class Results internal constructor(private val rows: List<Row>) {
        fun withTerms(terms: List<Row>, query: String): Results {
            if (terms.isEmpty()) return this
            val key = fold(query)
            val (sameWord, other) = terms.partition { it.text == key }
            val (codes, rest) = rows.partition { it.keys == key || it.full == key || it.fly == key }
            return Results((sameWord + codes + if (key.all { it in 'a'..'z' }) other + rest else rest + other).distinct())
        }
        val total get() = rows.size
        val pages get() = (total + 3) / 4
        fun page(number: Int): List<Row> {
            if (number !in 0 until pages) return emptyList()
            return rows.subList(number * 4, minOf(total, number * 4 + 4))
        }
    }

    fun find(query: String): List<Row> = search(query).page(0)

    fun search(query: String): Results {
        val q = fold(query)
        if (q.isEmpty()) return Results(if (query.isBlank()) all.take(3) else emptyList())
        // Multiple pieces can be in either order, e.g. "地图 google".
        // Keep separate search terms on the same displayed spelling.
        val parts = query.trim().split(gaps).map(::fold).filter(String::isNotEmpty).distinct()
        val exact = ArrayList<Row>(4)
        val chinese = ArrayList<Row>(4)
        val start = ArrayList<Row>(4)
        val part = ArrayList<Row>(4)
        for (word in all) {
            when {
                word.folded == q || word.keys == q || word.full == q || word.fly == q -> exact.add(word)
                // A whole Chinese name such as 地图 beats a longer prefix (地图API接口).
                word.chinese == q && word.folded.contains(q) -> chinese.add(word)
                word.folded.startsWith(q) || word.keys.startsWith(q) ||
                    word.full.startsWith(q) || word.fly.startsWith(q) -> start.add(word)
                word.matches(q) || (parts.size > 1 && parts.all { word.matches(it) }) -> part.add(word)
            }
        }
        return Results(exact.apply {
            addAll(chinese)
            addAll(start)
            addAll(part)
        })
    }

    private fun Row.matches(q: String) = q in folded || q in keys || q in full || q in fly

    companion object {
        private val gaps = Regex("[\\s　]+")
        private fun fold(s: String) = buildString {
            for (c in s) when (c) {
                '－', '-' -> Unit
                in 'Ａ'..'Ｚ' -> append('a' + (c - 'Ａ'))
                in 'ａ'..'ｚ' -> append('a' + (c - 'ａ'))
                else -> if (!c.isWhitespace()) append(c.lowercaseChar())
            }
        }
        private val letters = Regex("[a-z]{4,31}")
        fun read(lines: Sequence<String>): MixedWordBook {
            val rows = lines.map { line ->
                val fields = line.split('\t')
                require(fields.size == 4 && fields[0].isNotBlank() && letters.matches(fields[1]))
                require(fields.drop(2).all { it.isEmpty() || letters.matches(it) })
                Row(fields[0], fields[1], fields[2], fields[3])
            }.toList()
            require(rows.isNotEmpty() && rows.map { it.keys }.distinct().size == rows.size)
            return MixedWordBook(rows)
        }
    }
}
