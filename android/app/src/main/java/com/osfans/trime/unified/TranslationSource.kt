// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.text.InputType
import android.view.inputmethod.EditorInfo

/** The offline translator can request a temporary language, but never a change in another app. */
internal object TranslationSource {
    fun marker(application: String, chinese: Boolean) =
        application + if (chinese) ".translation.zh" else ".translation.en"

    fun requestedAscii(
        application: String,
        owner: String?,
        type: Int,
        flags: Int,
        field: String?,
        command: String? = field,
    ): Boolean? {
        if (application.isBlank() || owner != application ||
            type and (InputType.TYPE_MASK_CLASS or InputType.TYPE_MASK_VARIATION) != InputType.TYPE_CLASS_TEXT ||
            flags and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING == 0 ||
            flags and EditorInfo.IME_FLAG_FORCE_ASCII != 0
        ) return null
        val zh = marker(application, true)
        val en = marker(application, false)
        if (field != zh && field != en) return null
        return when (command) {
            zh -> false
            en -> true
            else -> null
        }
    }

    fun canApply(stillFocused: Boolean, composing: Boolean, hasRawInput: Boolean) =
        stillFocused && !composing && !hasRawInput
}
