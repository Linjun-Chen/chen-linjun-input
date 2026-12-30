// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.ClipDescription
import android.content.Context
import android.text.InputType
import android.view.inputmethod.EditorInfo
import com.osfans.trime.util.appContext

object PrivacyControls {
    private val prefs by lazy { appContext.getSharedPreferences("unified_privacy", Context.MODE_PRIVATE) }
    val enabled get() = prefs.getBoolean("enabled", false)
    @Volatile private var sensitiveEditor = false
    @Volatile var keyboardActive = false
    @Volatile internal var editingDraft = false
    val blocksHistory get() = enabled || sensitiveEditor || editingDraft

    fun setEnabled(value: Boolean) {
        prefs.edit().putBoolean("enabled", value).apply()
        if (value) ImeDiagnostics.configure(false)
    }

    fun enter(info: EditorInfo?) { sensitiveEditor = password(info) }

    fun password(info: EditorInfo?): Boolean {
        if (info == null) return false
        val type = info.inputType
        return when (type and InputType.TYPE_MASK_CLASS) {
            InputType.TYPE_CLASS_NUMBER -> type and InputType.TYPE_MASK_VARIATION == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            InputType.TYPE_CLASS_TEXT -> when (type and InputType.TYPE_MASK_VARIATION) {
                InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD -> true
                else -> false
            }
            else -> false
        }
    }

    fun mayRemember(description: ClipDescription, text: String): Boolean {
        if (blocksHistory || text.length > 262_144 ||
            description.extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true
        ) return false
        val trimmed = text.trim()
        if (trimmed.length in 4..8 && trimmed.all(Char::isDigit)) return false
        if (trimmed.length <= 32 && trimmed.all { it.isDigit() || it == ' ' || it == '-' } &&
            trimmed.count(Char::isDigit) in 13..19
        ) return false
        return !secretLabel.containsMatchIn(trimmed.take(240))
    }

    private val secretLabel = Regex("""(?i)(?:password|passwd|passcode|密码|验证码|银行卡号|信用卡号)[\s：:=]+\S""")
}
