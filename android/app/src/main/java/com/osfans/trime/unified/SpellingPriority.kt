// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** Dialog state only. Cancel and Back discard all draft changes. */
internal class SpellingPriority(
    private val original: Set<InputOptions.Fuzzy>,
    private val originalOrder: Boolean,
) {
    private val selected = original.toMutableSet()
    var preferExact = originalOrder
    fun enabled(group: InputOptions.Fuzzy) = group in selected
    fun select(group: InputOptions.Fuzzy, active: Boolean) {
        if (active) selected.add(group) else selected.remove(group)
    }

    enum class Change { NONE, ORDER, SOUNDS }
    fun change() = when {
        original != selected -> Change.SOUNDS
        originalOrder != preferExact -> Change.ORDER
        else -> Change.NONE
    }

    fun tip(detailed: Boolean, fullPinyin: Boolean, streets: Boolean): Pair<String, String> {
        if (!preferExact) return "沿用原顺序。近音词有时会排在前面。" to
            "Keeps the original order. A similar sound may come first."
        if (!fullPinyin) return "切回中文全拼后才会调整顺序。双拼保持原样。" to
            "Switch to Full Pinyin to use this order. Double Pinyin stays the same."
        if (streets) return "已开启地址优先。关掉地址优先后才会调整长词顺序。" to
            "Street priority is on. Turn it off to reorder longer words."
        if (selected.none { it != InputOptions.Fuzzy.NL }) return "下面开启 z、c、s 或 in 这几组近音中的任意一组后生效。" to
            "Turn on a pair below starting with z, c, s or in to use this order."
        if (!detailed) return "打全三到五个字的拼音，读音相符的词可以排第一。近音词还能点选。" to
            "For 3–5 characters, an exact spelling can come first. You can still tap a similar sound."
        val example = when {
            enabled(InputOptions.Fuzzy.IN) -> "jinmidu → 紧密度"
            enabled(InputOptions.Fuzzy.Z) -> "zhixingli → 执行力"
            enabled(InputOptions.Fuzzy.C) -> "chengxuyuan → 程序员"
            else -> "shijianbiao → 时间表"
        }
        return "$example。打全三到五个字的拼音时，前五个词里有读音相符的就优先考虑。空格选第一个，近音词仍可点选。" to
            "$example. For 3–5 characters, a matching word in the first five can move to the front. Space picks the first word. Tap to choose an alternative."
    }
}
