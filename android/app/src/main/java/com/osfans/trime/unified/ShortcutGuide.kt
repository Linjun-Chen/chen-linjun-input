// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** Works offline. Only saved preferences and a user-chosen example are needed. */
internal object ShortcutGuide {
    fun next(full: Boolean, fly: Boolean, english: Boolean, letters: String = "", flyFirst: Boolean = false): String {
        val code = if (letters.isBlank()) { if (english) "the letters" else "简写" } else if (english) letters else "「$letters」"
        if (fly && flyFirst) {
            if (english) {
                val keyboard = if (full) "full Pinyin or Flypy" else "Flypy"
                return "Type $code in $keyboard. Check the first reply and press Space to insert it."
            }
            val keyboard = if (full) "全拼或小鹤双拼" else "小鹤双拼"
            return "用" + keyboard + "打$code。先看第一项，按空格就能填入。"
        }
        if (english) return when {
            full && fly -> "Type $code. In full Pinyin, press Space for the first choice. In Flypy, tap the reply."
            full -> "Type $code in full Pinyin. Press Space for the first choice."
            fly -> "Type $code in Flypy and tap the reply. Any existing first choice stays in place."
            else -> "Both switches are off. Tap Tools → Phrases, or open My dictionary → Where shortcuts appear."
        }
        return when {
            full && fly -> "打$code。全拼按空格选第一项，小鹤双拼点选那句话。"
            full -> "用全拼打$code，按空格选第一项。"
            fly -> "用小鹤双拼打$code，点选那句话。原来有首选时，它仍排第一。"
            else -> "两种键盘的简写都关了。请点「工具 → 常用语」，或去「我的词典 → 在哪种键盘显示简写」打开。"
        }
    }
}
