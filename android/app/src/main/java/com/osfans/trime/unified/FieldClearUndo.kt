// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.text.SpannedString
import android.text.TextUtils
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection

/** One reversible clear in the current input connection, stored only in memory. */
internal class FieldClearUndo {
    private data class Draft(val text: CharSequence, val start: Int, val end: Int)
    private data class Cleared(val owner: InputConnection, val draft: Draft)

    private var cleared: Cleared? = null

    fun available(connection: InputConnection?) = cleared?.let { it.owner === connection } == true

    fun forget() { cleared = null }

    fun clear(connection: InputConnection): Boolean = guarded {
        val draft = read(connection) ?: return@guarded false
        if (draft.text.isEmpty()) return@guarded false
        connection.beginBatchEdit()
        try {
            if (!connection.setSelection(0, draft.text.length)) return@guarded false
            // Some editors return a window of text. Verify the entire selection before deleting.
            val complete = TextUtils.equals(connection.getSelectedText(0), draft.text) &&
                connection.getTextBeforeCursor(1, 0)?.isEmpty() == true &&
                connection.getTextAfterCursor(1, 0)?.isEmpty() == true
            if (!complete || !connection.commitText("", 1)) {
                connection.setSelection(draft.start, draft.end)
                return@guarded false
            }
            cleared = Cleared(connection, draft)
            true
        } finally {
            connection.endBatchEdit()
        }
    }

    fun restore(connection: InputConnection): Boolean = guarded {
        val saved = cleared?.takeIf { it.owner === connection } ?: return@guarded false
        val current = read(connection) ?: return@guarded false
        if (current.text.isNotEmpty() || current.start != 0 || current.end != 0 ||
            connection.getTextBeforeCursor(1, 0)?.isEmpty() != true ||
            connection.getTextAfterCursor(1, 0)?.isEmpty() != true
        ) return@guarded false
        connection.beginBatchEdit()
        try {
            val draft = saved.draft
            if (!connection.commitText(draft.text, 1)) return@guarded false
            forget()
            if (TextUtils.equals(read(connection)?.text, draft.text)) connection.setSelection(draft.start, draft.end)
            true
        } finally {
            connection.endBatchEdit()
        }
    }

    private fun read(connection: InputConnection): Draft? {
        val request = ExtractedTextRequest().apply {
            hintMaxChars = MAX_CHARS + 1
            flags = InputConnection.GET_TEXT_WITH_STYLES
        }
        val extracted = connection.getExtractedText(request, 0) ?: return null
        val text = extracted.text ?: return null
        if (extracted.startOffset != 0 || extracted.partialStartOffset != -1 || text.length > MAX_CHARS ||
            extracted.selectionStart !in 0..text.length || extracted.selectionEnd !in 0..text.length ||
            '\uFFFC' in text
        ) return null
        return Draft(SpannedString.valueOf(text), extracted.selectionStart, extracted.selectionEnd)
    }

    private inline fun guarded(action: () -> Boolean) = try {
        action()
    } catch (_: RuntimeException) {
        false
    }

    private companion object {
        const val MAX_CHARS = 65_536
    }
}
