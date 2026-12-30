// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** The OS determines the current step. Never infer permission from an earlier button tap. */
internal enum class KeyboardSetup {
    DISABLED, SELECT, ACTIVE;

    data class Step(val heading: String, val instruction: String, val button: String)

    fun guide(name: String, english: Boolean): Step? = when (this) {
        DISABLED -> if (english) Step(
            "1 of 2  ·  Enable the keyboard",
            "Turn on $name in Android settings, then come back. You can type offline. No account or microphone required.",
            "Open keyboard settings",
        ) else Step(
            "第 1 步，共 2 步 · 启用键盘",
            "在系统设置里打开「$name」的开关，再回到这里。打字可以离线使用，无需登录或开启麦克风。",
            "去系统设置启用",
        )
        SELECT -> if (english) Step(
            "2 of 2  ·  Choose the keyboard",
            "Select $name from the list. You can switch back at any time.",
            "Choose keyboard",
        ) else Step(
            "第 2 步，共 2 步 · 选择键盘",
            "在列表里点「$name」。以后也能随时切换回原来的键盘。",
            "选择键盘",
        )
        ACTIVE -> null
    }
}
