// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** The presentation layer has no effect on the editor, candidate list or Rime configuration. */
internal object KeyboardSurface {
    fun showPreedit(enabled: Boolean, schema: String, ascii: Boolean, composing: String?): Boolean =
        enabled || ascii || (schema != "rime_ice" && schema != "double_pinyin_flypy") ||
            composing.isNullOrBlank() || !Character.isLetter(composing.codePointAt(0))

    // Keep custom app actions readable on both keyboard surfaces.
    private val captionBreaks = Regex("""[\p{Z}\p{Cc}\u202A-\u202E\u2066-\u2069]+""")

    fun enter(label: String, chinese: Boolean): String = when (label) {
        "Enter", "回车", "↩", "↵" -> "↵"
        "前往" -> if (chinese) label else "Go"
        "下个" -> if (chinese) "下一项" else "Next"
        "上个" -> if (chinese) "上一项" else "Prev"
        "发送" -> if (chinese) label else "Send"
        "完成" -> if (chinese) label else "Done"
        "搜索" -> if (chinese) label else "Search"
        else -> label.replace(captionBreaks, " ").trim().ifEmpty { if (chinese) "操作" else "Action" }
    }

    /** An active Rime composition consumes Return before the editor sees the key. */
    fun letterEnter(label: String, chinese: Boolean, composing: Boolean, ascii: Boolean, schema: String): String {
        val raw = composing && !ascii &&
            (schema == "rime_ice" || schema == "double_pinyin_flypy" || schema == "melt_eng")
        if (raw) return if (chinese) "原文" else "Raw"
        return enter(label, chinese)
    }

    /** Only literal Chinese caps use direct insertion. Keep ASCII and shortcut handling in Rime. */
    fun literalMark(label: String, modified: Boolean): String? =
        if (!modified && (label == "，" || label == "。" || label == "、")) label else null

    fun optical(label: String) = label.length == 1 && label[0] in "，。、：；？！,.!?;:'\"/*⌫⇧"

    val pad = listOf(
        listOf("+", "1", "2", "3", "⌫"),
        listOf("-", "4", "5", "6", "×"),
        listOf("/", "7", "8", "9", "="),
        listOf("ABC", ".", "0", "␣", "↵"),
    )

    fun symbols(english: Boolean) = if (english) {
        listOf(",", "?", "!", "'", "\"", "@", "#", "%")
    } else {
        listOf("，", "。", "、", "？", "！", "@", "#", "%")
    }

    val math = listOf(
        listOf("²", "³", "√", "±", "π", "≠", "≤", "≥"),
        listOf("(", ")", "<", ">", ":", "÷", "×", "="),
    )
}
