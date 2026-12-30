// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** Keep a sentence cue stable across the spaces typed just after its subject. */
internal object EnglishEditorWindow {
    private const val CONTENT = 96
    private const val EXTRA = 2
    const val REQUEST_BEFORE = CONTENT + EXTRA
    const val LOOK_AHEAD = 2

    data class Slice(val before: String, val after: String, val atStart: Boolean)

    // Inspect a bounded suffix. Never trim the actual spaces used by commit or stale-tap checks.
    private val ending = Regex("[.!?][ \\t]+(?:He|She|It|They)([ \\t]{1,2})\\z")

    @JvmStatic
    fun split(text: CharSequence, caret: Int, offset: Int): Slice? {
        if (offset < 0 || caret !in 1..text.length) return null
        val padding = if (caret == text.length && caret > CONTENT && text[caret - 1] in " \t") {
            val suffix = text.subSequence((caret - CONTENT).coerceAtLeast(0), caret)
            ending.find(suffix)?.groupValues?.get(1)?.length ?: 0
        } else 0
        val start = (caret - CONTENT - padding).coerceAtLeast(0)
        return Slice(
            text.subSequence(start, caret).toString(),
            text.subSequence(caret, caret + minOf(LOOK_AHEAD, text.length - caret)).toString(),
            offset == 0 && start == 0,
        )
    }
}
