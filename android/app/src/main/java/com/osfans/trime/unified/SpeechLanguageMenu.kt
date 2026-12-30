// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** Describe installed recognizers by use. Labels can change without changing saved IDs. */
internal object SpeechLanguageMenu {
    data class Choice(val id: String, val name: String, val detail: String)

    fun choices(standard: Boolean, mixed: Boolean, precision: Boolean, english: Boolean) = buildList {
        fun text(zh: String, en: String) = if (english) en else zh
        if (standard) add(Choice("auto", text("中英自动", "Auto"),
            text("有时说中文，有时说英文。", "Switch languages between sentences.")))
        if (mixed) add(Choice(VoiceEngine.X_ASR, text("中英混说", "Mixed speech"),
            text("同一句里夹着英文，比如「打开 Google Drive」。",
                "Mix Mandarin and English in one sentence, such as 打开 Google Drive.")))
        if (standard) {
            add(Choice("zh", text("普通话", "Mandarin"),
                text("一直说中文，按普通话识别。", "For speech entirely in Mandarin.")))
            add(Choice("en", text("英语", "English"),
                text("只说英语，使用标准语音包。", "English only, using the standard speech pack.")))
        }
        if (precision) add(Choice(VoiceEngine.PARAKEET, text("英语精听", "Precision English"),
            text("全程英语。首次打开要多等一会儿。", "For English dictation. Takes longer to start.")))
    }

    /** A picker may outlive its original list if a pack is changed. */
    fun canSave(id: String, current: String, available: List<Choice>) =
        id != current && available.any { it.id == id }

    fun suggestPicker(completed: Boolean, addedSpeech: Boolean, readyChoices: Int) =
        completed && addedSpeech && readyChoices > 1
}
