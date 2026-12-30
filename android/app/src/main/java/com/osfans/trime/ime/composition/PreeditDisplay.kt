// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.ime.composition

import com.osfans.trime.core.CompositionProto
import com.osfans.trime.unified.KeyboardSurface

/** Keyboard overlay only. Never replace the editor or engine composition with the shortened text. */
internal object PreeditDisplay {
    private val hidden = CompositionProto()

    fun render(data: CompositionProto, schema: String, ascii: Boolean): CompositionProto {
        if (data.length == 0) return hidden
        val text = data.preedit ?: return data
        if (KeyboardSurface.showPreedit(false, schema, ascii, text)) return data

        // A partial choice can leave "淘宝首页s". Keep the converted prefix. Using a
        // prefix instead of splicing characters also preserves existing touch offsets.
        var end = text.length
        while (end > 0) {
            val cp = text.codePointBefore(end)
            if (Character.isIdeographic(cp)) break
            end -= Character.charCount(cp)
        }
        if (end == 0) return hidden
        if (end == text.length) return data
        // Leave a trailing literal number or a symbol command available for editing.
        if (text[end] == '/' || text[end].isDigit() || (end until text.length).none { text[it].isLetter() }) return data
        // Use UTF-16 display indices, not the engine's original selection or cursor.
        return CompositionProto(
            length = end,
            cursorPos = data.cursorPos.coerceIn(0, end),
            selStart = 0,
            selEnd = end,
            preedit = text.substring(0, end),
        )
    }
}
