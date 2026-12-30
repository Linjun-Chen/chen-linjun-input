// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import java.io.DataInputStream
import java.io.InputStream
import java.util.PriorityQueue
import kotlin.math.exp

internal class EnglishModelTokens(source: InputStream) {
    private data class Word(val id: Int, val text: String)
    private data class Scored(val word: Word, val value: Float)

    private val bytes: IntArray
    private val rules: Map<Int, Int>
    private val words: List<Word>

    init {
        DataInputStream(source.buffered()).use { reader ->
            require(reader.readInt() == 0x53454e31)
            bytes = IntArray(256) { reader.readUnsignedShort() }
            val ruleCount = reader.readInt()
            require(ruleCount == 50_000)
            val allRules = HashMap<Int, Int>(70_000)
            repeat(ruleCount) { order ->
                val key = pair(reader.readUnsignedShort(), reader.readUnsignedShort())
                allRules[key] = (order shl 16) or reader.readUnsignedShort()
            }
            rules = allRules
            val wordCount = reader.readInt()
            require(wordCount in 10_000..VOCABULARY)
            words = List(wordCount) {
                val id = reader.readUnsignedShort()
                require(id < VOCABULARY)
                val token = ByteArray(reader.readUnsignedByte())
                reader.readFully(token)
                Word(id, token.toString(Charsets.US_ASCII))
            }
            require(reader.read() == -1)
        }
    }

    fun encode(text: String): LongArray {
        val result = ArrayList<Long>()
        for (piece in SPLIT.findAll(text)) {
            val input = piece.value.toByteArray(Charsets.UTF_8)
            val symbols = IntArray(input.size) { bytes[input[it].toInt() and 255] }
            var size = symbols.size
            while (size > 1) {
                var bestOrder = Int.MAX_VALUE
                var bestPosition = -1
                var merged = 0
                for (index in 0 until size - 1) {
                    val action = rules[pair(symbols[index], symbols[index + 1])] ?: continue
                    val order = action ushr 16
                    if (order < bestOrder) {
                        bestOrder = order
                        bestPosition = index
                        merged = action and 65535
                    }
                }
                if (bestPosition < 0) break
                symbols[bestPosition] = merged
                System.arraycopy(symbols, bestPosition + 2, symbols, bestPosition + 1, size - bestPosition - 2)
                size--
            }
            repeat(size) { result.add(symbols[it].toLong()) }
        }
        return result.toLongArray()
    }

    fun topWords(logit: (Int) -> Float): List<String> {
        // Case variants of a word share their support, after selecting the top valid tokens.
        val order = compareBy<Scored> { it.value }.thenByDescending { it.word.id }
        val best = PriorityQueue(24, order)
        for (word in words) {
            val value = logit(word.id)
            val minimum = best.peek()
            if (!value.isFinite()) continue
            if (best.size < 24) {
                best.add(Scored(word, value))
            } else if (value > minimum.value || value == minimum.value && word.id < minimum.word.id) {
                best.poll()
                best.add(Scored(word, value))
            }
        }
        val strongest = best.maxOfOrNull { it.value } ?: return emptyList()
        val scores = mutableMapOf<String, Double>()
        for ((word, value) in best) {
            scores.merge(word.text, exp((value - strongest).toDouble()), { a, b -> a + b })
        }
        return scores.entries.sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { it.key })
            .take(3).map { it.key }
    }

    companion object {
        const val VOCABULARY = 50_257

        // Byte-level GPT-2 splits words and punctuation before applying byte-pair merges.
        // Spell out Unicode whitespace so Android ICU and the Java test JVM agree.
        private const val SPACE = "\\u0009-\\u000D\\u0085\\p{Z}"
        private val SPLIT = Regex("'s|'t|'re|'ve|'m|'ll|'d| ?\\p{L}+| ?\\p{N}+| ?[^$SPACE\\p{L}\\p{N}]+|[$SPACE]+(?![^$SPACE])|[$SPACE]+")
        private fun pair(left: Int, right: Int) = (left shl 16) or right
    }
}

