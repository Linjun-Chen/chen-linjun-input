// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** In-place practice. No saved state, keyboard drafts or input logs. */
internal object FinderPractice {
    const val EDITOR = "suishen-word-practice"
    fun allowPublicWords(
        own: Boolean, editor: String?, noLearning: Boolean, ordinaryText: Boolean, privateMode: Boolean,
    ) = own && editor == EDITOR && noLearning && ordinaryText && !privateMode

    enum class Result { EMPTY, TYPING, MATCH, RETRY }

    fun check(target: String, current: CharSequence?, composing: Boolean): Result = when {
        current.isNullOrEmpty() || target.isEmpty() -> Result.EMPTY
        composing -> Result.TYPING
        target.contentEquals(current) -> Result.MATCH
        target.startsWith(current) -> Result.TYPING
        else -> Result.RETRY
    }

    // Examples control how much we explain. A practice prompt should always
    // use the best known spelling, including when examples are hidden.
    data class Lesson(val keys: String, val full: String?) {
        fun showFullSwitch(fullMode: Boolean, empty: Boolean) = fullMode && empty && full != null

        // Only the trial's own explicit retry action may start over.
        fun retryFull(active: String, result: Result): String? =
            full?.takeIf { result == Result.RETRY && active == keys && it != active && it.isNotEmpty() }
    }

    fun lesson(initials: String, tip: ReadingTip.Choice?, spelling: String?, split: Boolean): Lesson {
        if (split) return Lesson("", null)
        val full = (tip?.full ?: spelling)?.filterNot { it.isWhitespace() }
            ?.takeIf { it.length in 2..40 && it.all { ch -> ch in 'a'..'z' } }
        val keys = tip?.keys ?: full ?: initials
        return Lesson(keys, full?.takeUnless { it == keys })
    }
}
