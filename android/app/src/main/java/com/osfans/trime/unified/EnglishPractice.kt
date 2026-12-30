// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** The example follows live settings in either toolbar mode. Never place text in the editor. */
internal object EnglishPractice {
    fun prompt(on: Boolean, phrases: Boolean, repeat: Boolean, model: Boolean): String? = when {
        !on -> null
        repeat && !model -> "I like green tea. Do you have green"
        phrases -> "Google"
        else -> "thank"
    }

    fun hint(on: Boolean, phrases: Boolean, repeat: Boolean, model: Boolean, english: Boolean): String {
        val sample = prompt(on, phrases, repeat, model)
        if (sample == null) return if (english) "Off. Your other choices are saved." else "联想已关闭。其他选择会保留。"
        val target = if (repeat && !model) "tea" else if (phrases) "Drive" else "you"
        val extra = if (target != "Drive") "" else if (english) " Check More if needed." else "没看到就点「更多」。"
        return if (english) "In English, type $sample and look for $target above the keys.$extra"
        else "切到英文，试着打 $sample，在键盘上方找 $target。$extra"
    }
}
