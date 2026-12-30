// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/**
 * One opt-in session. Never stores a key, utterance, timestamp, input length sequence,
 * app identity, or candidate. Timings are short bounded samples, never persisted.
 */
internal class SessionMetrics {
    private class Timings {
        private val samples = IntArray(200)
        private var next = 0
        private var size = 0

        fun add(ms: Long?) {
            if (ms == null || ms !in 0L..600_000L) return
            samples[next] = ms.toInt()
            next = (next + 1) % samples.size
            if (size < samples.size) size++
        }

        fun summary(): Timing? {
            if (size == 0) return null
            val sorted = samples.copyOf(size).apply { sort() }
            return Timing(size, sorted[(size * 9 - 1) / 10])
        }
    }

    data class Timing(val count: Int, val p90Ms: Int)
    data class Summary(
        val commits: Int,
        val ranked: Int,
        val first: Int,
        val backspaces: Int,
        val pages: Int,
        val characters: Long,
        val voiceResults: Int,
        val insert: Timing?,
        val show: Timing?,
        val start: Timing?,
        val preDraw: Timing?,
        val voice: Timing?,
    ) {
        val empty: Boolean get() = commits == 0 && backspaces == 0 && pages == 0 && voiceResults == 0 &&
            show == null && start == null && preDraw == null
    }

    private var commits = 0
    private var ranked = 0
    private var first = 0
    private var backspaces = 0
    private var pages = 0
    private var characters = 0L
    private var voiceResults = 0
    private val insert = Timings()
    private val show = Timings()
    private val start = Timings()
    private val preDraw = Timings()
    private val voice = Timings()

    @Synchronized fun backspace() { backspaces++ }
    @Synchronized fun page() { pages++ }
    @Synchronized fun frame(committed: Boolean, startMs: Long?, viewMs: Long) {
        if (committed) {
            start.add(startMs)
            show.add(viewMs)
        } else preDraw.add(viewMs)
    }

    @Synchronized fun insertion(count: Int, index: Int?, candidateMs: Long?) {
        if (count <= 0) return
        commits++
        characters += count
        if (index != null && index >= 0) {
            ranked++
            if (index == 0) first++
        }
        insert.add(candidateMs)
    }

    @Synchronized fun speech(ms: Long) {
        voiceResults++
        voice.add(ms)
    }

    @Synchronized fun snapshot() = Summary(
        commits, ranked, first, backspaces, pages, characters, voiceResults,
        insert.summary(), show.summary(), start.summary(), preDraw.summary(), voice.summary(),
    )
}
