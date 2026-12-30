// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

internal object VoiceFixForm {
    const val limit = 50
    enum class Issue { MISSING, WRONG, RIGHT, SAME, TAKEN, FULL, STALE }
    data class Checked(
        val entries: Map<String, String>,
        val heard: List<String> = emptyList(),
        val issue: Issue? = null,
        val line: Int = 0,
    ) {
        val rules: String get() = entries.entries.joinToString("\n") { "${it.key}=${it.value}" }
    }

    // All or nothing. Preserve the existing one-key-per-line backup format.
    fun check(saved: Map<String, String>, original: String?, input: String, desired: String): Checked {
        fun reject(kind: Issue, row: Int = 0) = Checked(saved, issue = kind, line = row)
        fun invalid(s: String) = s.length > 48 || s.any { it == '=' || Character.isISOControl(it.code) }
        if (original != null && original !in saved) return reject(Issue.STALE)
        val correct = desired.trim()
        if (input.isBlank()) return reject(Issue.MISSING)
        if (correct.isEmpty() || invalid(correct)) return reject(Issue.RIGHT)
        val items = saved.toMutableMap()
        if (original != null) items.remove(original)
        val seen = linkedSetOf<String>()
        for ((i, line) in input.lineSequence().withIndex()) {
            val source = line.trim()
            if (source.isEmpty() || !seen.add(source)) continue
            if (source.length < 2 || invalid(source)) return reject(Issue.WRONG, i + 1)
            if (source == correct) return reject(Issue.SAME, i + 1)
            if (source in items) return reject(Issue.TAKEN, i + 1)
            if (items.size == limit) return reject(Issue.FULL, i + 1)
            items[source] = correct
        }
        if (seen.isEmpty()) return reject(Issue.MISSING)
        return Checked(items, seen.toList())
    }

    data class Example(val raw: String, val formatted: String, val suggestion: String?)
    fun preview(entry: Checked, sentence: String, numbers: Boolean, spacing: Boolean): Example {
        require(entry.issue == null && sentence.length in 1..240)
        val draft = DictationEditor.draft(sentence, VoicePhraseHints.suggest(sentence, ""), entry.rules, true, numbers, spacing)
        val suggestion = if (draft.personalSuggestion) {
            draft.withAcceptedTerms(java.util.BitSet().apply { set(0) })
        } else null
        return Example(draft.raw, draft.formatted, suggestion)
    }
}
