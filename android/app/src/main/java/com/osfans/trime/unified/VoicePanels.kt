// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** Only remember which part is open in each layout. No recordings or text. */
internal class VoicePanels(simple: String? = null, full: String? = null) {
    enum class Area { INSERTION, SHORT, RECORDING, RECOGNITION, TERMS, OUTPUT }

    private fun restore(key: String?) = Area.entries.firstOrNull { it.name == key }
    private val shown = arrayOf(restore(simple), restore(full))
    operator fun get(full: Boolean) = shown[if (full) 1 else 0]
    fun open(full: Boolean, key: String, toggle: Boolean = false): Boolean {
        val next = restore(key) ?: return false
        shown[if (full) 1 else 0] = if (toggle && this[full] == next) null else next
        return true
    }
    fun collapse(full: Boolean): Area? = this[full]?.also { shown[if (full) 1 else 0] = null }
}

internal class VoiceOverview(private val english: Boolean) {
    private fun t(zh: String, en: String) = if (english) en else zh

    fun shortInsert(direct: Boolean, checkSound: Boolean) =
        if (direct && checkSound) t("听清就写入，没听清先确认", "Insert unless unclear") else insert(direct)

    fun insert(direct: Boolean) =
        if (direct) t("直接写入原稿", "Insert original") else t("先看草稿", "Review first")

    fun finish(pause: Int) = when (pause) {
        900 -> t("停顿 0.9 秒结束", "Stop after a 0.9 s pause")
        1700 -> t("停顿 1.7 秒结束", "Stop after a 1.7 s pause")
        3000 -> t("停顿 3 秒结束", "Stop after a 3 s pause")
        else -> t("手动结束", "Stop manually")
    }

    fun limit(seconds: Int) =
        if (seconds > 0) t("最长 $seconds 秒", "Up to $seconds s") else t("不限时", "No limit")

    fun space(action: String, pause: Int, direct: Boolean) = when (action) {
        "HOLD" -> t("按住空格说，松手结束", "Hold space, release to finish") + " · " + insert(direct)
        "PAUSE" -> t("长按空格开始", "Hold space to start") + " · " + finish(pause) + " · " + insert(direct)
        else -> t("已关闭长按空格说话", "Spacebar dictation is off")
    }

    fun long(start: Boolean, direct: Boolean, pause: Int, seconds: Int): String {
        val instruction = if (start) t("点麦克风就能说", "Tap the mic to speak")
            else t("点麦克风，再点录音", "Tap the mic, then Record")
        return listOf(instruction, finish(pause), limit(seconds), insert(direct)).joinToString(" · ")
    }

    fun terms(count: Int) = if (count > 0) t("已保存 $count 种写法", "$count saved spellings")
        else t("教它写对人名和品牌", "Teach names and brands")

    fun output(spaces: Boolean, numbers: Boolean, review: Boolean): String = buildList {
        if (spaces) add(t("中英留空格", "Mixed spacing"))
        if (numbers) add(t("时间和金额用数字", "Times and amounts in digits"))
        if (review) add(t("建议改字", "Word suggestions"))
        if (isEmpty()) add(t("只整理说话时的重复和排版", "Tidy repeats and layout"))
    }.joinToString(" · ")
}
