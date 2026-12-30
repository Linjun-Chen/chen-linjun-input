// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.core

import java.lang.ref.WeakReference

/** The revision changes with the engine menu. It retains no words or typed text. */
class CandidateRevision internal constructor(page: Candidates.Paged? = null) {
    private val current = page?.let { WeakReference(it) }

    internal fun displays(page: Candidates.Paged): Boolean = current?.get() === page
}

/** Invalidated when the editor closes, even if the same word is shown again. */
class CandidateTicket internal constructor(private val revision: CandidateRevision) {
    @Volatile private var active = true

    internal fun cancel() { active = false }

    internal fun matches(now: CandidateRevision): Boolean = active && revision === now
}

internal object CandidateActions {
    data class Alternative(val index: Int, val pronoun: Char, val changes: Int) {
        fun description(original: String, chinese: Boolean): String {
            val preview = original.map { if (it in "他她它") pronoun else it }.joinToString("")
            return title(chinese) + (if (chinese) "，" else ", ") + preview
        }

        fun title(chinese: Boolean): String = when {
            changes == 2 && chinese -> "两处换成「$pronoun」"
            changes == 2 -> "Use $pronoun in both places"
            chinese -> "换成「$pronoun」"
            else -> "Use $pronoun"
        }
    }

    /** Text and menu options exist only while the corresponding editor is visible. */
    class Panel(
        val index: Int,
        row: List<CandidateProto>,
        val chinese: Boolean,
        explain: Boolean,
        noLearning: Boolean,
        pageSize: Int = 7,
    ) {
        private val item = row.first()
        val text = item.text
        val choices = if (index == 0) alternatives(row, text, pageSize) else emptyList()
        val canForget = !noLearning && !item.isReadingAlternative
        val choose = if (chinese) "选用「$text」" else "Choose $text"
        val close = if (chinese) "关闭" else "Close"
        val forget = if (chinese) "忘记这个词" else "Forget this word"
        val confirm = if (chinese) "确认忘记" else "Confirm removal"
        val note = listOfNotNull(
            if (explain) item.sourceLabel(chinese) else null,
            if (!noLearning) null else if (chinese) "此处不记词频" else "Learning is off here",
        ).joinToString(" · ")
    }

    /** Keep both actions equally wide, even when their labels have different lengths. */
    fun sideBySide(width: Int, buttonWidths: List<Int>, gap: Int): Boolean =
        buttonWidths.size == 2 && gap >= 0 && width > gap &&
            buttonWidths.all { it > 0 && it <= (width - gap) / 2 }

    /** Only expose exact, first-page choices the local engine already returned. */
    fun alternatives(row: List<CandidateProto>, text: String, pageSize: Int = 7): List<Alternative> {
        if (pageSize != 5 && pageSize != 7 && pageSize != 9) return emptyList()
        val base = row.firstOrNull() ?: return emptyList()
        if (base.text != text || base.isReadingAlternative || text.length !in 3..16) return emptyList()
        val source = text.firstOrNull { it in "他她它" } ?: return emptyList()
        val count = text.count { it == source }
        if (count !in 1..2 || text.any { it in "他她它" && it != source }) return emptyList()
        val result = ArrayList<Alternative>(2)
        for (i in 1 until minOf(row.size, pageSize)) {
            val item = row[i]
            val word = item.text
            if (!item.isReadingAlternative || word.length != text.length || item.needsAnotherPick) continue
            val target = word[text.indexOf(source)]
            if (target == source || target !in "他她它" || word != text.replace(source, target)) continue
            if (result.none { it.pronoun == target }) result += Alternative(i, target, count)
        }
        return result
    }
}
