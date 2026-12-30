// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** In-memory navigation only. Mode changes never rewrite any typing preference. */
internal enum class TypingArea(val zh: String, val en: String, val summary: String, val hint: String) {
    WORDS("选字和整句", "Words and sentences", "选字顺序、常用句、查看词的来源", "Word order, everyday replies and sources"),
    STREETS("路名和专业词", "Streets and terms", "路名优先、打首字母找词", "Street names and initials"),
    MIXED("品牌和中英混输", "Brands and mixed words", "用中文键盘打英文、品牌和缩写", "English words, brands and abbreviations in Chinese"),
    ENGLISH("英文单词和空格", "English words and spaces", "英文键盘的纠错、补全和空格", "Spelling, completions and spacing in English"),
    NEXT("接着写和其他提示", "What comes next", "下一词、两个字母、日期和时间", "Next words, two letters and dates");

    companion object {
        fun restore(value: String?) = entries.firstOrNull { it.name == value }
    }
}

internal class TypingPanels(simple: String? = null, full: String? = null) {
    private val panels = arrayOf(TypingArea.restore(simple), TypingArea.restore(full))

    operator fun get(full: Boolean) = panels[if (full) 1 else 0]

    fun select(full: Boolean, group: TypingArea, toggle: Boolean = false) {
        forgetLinks(full)
        panels[if (full) 1 else 0] = if (toggle && this[full] == group) null else group
    }

    // Only navigation between sections. No words, field contents or preferences here.
    private val trails = Array(2) { mutableListOf<TypingArea>() }
    private fun trail(full: Boolean) = trails[if (full) 1 else 0]

    fun previous(full: Boolean): TypingArea? = trail(full).lastOrNull()
    fun snapshot(full: Boolean): String = trail(full).joinToString(",") { it.name }

    fun restoreTrail(full: Boolean, saved: String?) {
        val path = trail(full)
        path.clear()
        if (this[full] == null || saved.isNullOrEmpty()) return
        val areas = saved.split(',').map { TypingArea.restore(it) ?: return }
        if (areas.distinct().size == areas.size && areas.none { it == this[full] }) path.addAll(areas)
    }

    fun follow(full: Boolean, next: TypingArea) {
        val here = this[full]
        if (here == next) return
        val path = trail(full)
        val old = path.indexOf(next)
        if (old >= 0) path.subList(old, path.size).clear()
        else if (here != null) path.add(here)
        panels[if (full) 1 else 0] = next
    }

    fun back(full: Boolean): TypingArea? {
        val last = previous(full) ?: return null
        follow(full, last)
        return last
    }

    /** One press closes exactly one level. The original heading stays in view. */
    data class Step(val heading: TypingArea, val expanded: Boolean)

    fun stepOut(full: Boolean): Step? {
        val current = this[full] ?: return null
        back(full)?.let { return Step(it, true) }
        select(full, current, toggle = true)
        return Step(current, false)
    }

    /** Only a visible section owns Back. A scrolled-away panel must not steal it. */
    fun canStepOut(full: Boolean, headingVisible: Boolean, contentVisible: Boolean): Boolean =
        this[full] != null && (headingVisible || contentVisible)

    // Two independent return points. No search string, practice text or account data.
    class ReturnPoints(searchY: Int = 0, packsY: Int = 0) {
        var search = searchY.coerceAtLeast(0)
            private set
        var packs = packsY.coerceAtLeast(0)
            private set

        fun searchFrom(position: Int) { search = position.coerceAtLeast(0) }
        fun packsFrom(position: Int, fromSearch: Boolean) {
            packs = if (fromSearch) search else position.coerceAtLeast(0)
        }

        fun finishSearch(): Int = search.also { search = 0 }
        fun finishPacks(): Int = packs.also { packs = 0 }
    }

    fun forgetLinks(full: Boolean) = trail(full).clear()

    companion object {
        fun backspaceHelp(clear: Boolean) = if (clear) {
            "按住退格，滑到「清空输入框」再松手。清空后可在键盘顶栏撤销。" to
                "Hold Backspace, slide to Clear field, and release. Use Undo in the keyboard toolbar to restore the draft."
        } else {
            "按住退格会一直删，松手就停。想一次清空，请改选「上滑清空」。" to
                "Hold Backspace to keep deleting. Release to stop. To clear the entire field, choose Swipe up to clear."
        }

        fun extraNeedsWords(show: Boolean, streets: Int, science: Boolean, sentences: Boolean) =
            show && streets == 0 && science && !sentences

        fun needsCompletions(slot: Boolean, completion: Boolean) = slot && !completion

        fun returnLabel(area: TypingArea, english: Boolean) =
            if (english) "Back to " + area.en else "返回「" + area.zh + "」"

        fun modeCaption(full: Boolean, pin: String?, english: Boolean,
                        fullOrder: List<String> = ToolbarChoices.tools(true, pin)): String {
            val names = (if (full) fullOrder else ToolbarChoices.tools(false, pin)).joinToString(" · ") { ToolbarChoices.title(it, english) }
            return when {
                full && names.isEmpty() -> if (english) "Key hints on. Open Tools for shortcuts." else "显示按键小字，中间留空。需要时点「工具」。"
                full && english -> "Key hints on. Toolbar order\n$names\nFind other buttons in Tools."
                full -> "显示按键小字。工具栏从左到右是\n$names\n放不下的按钮在「工具」里。"
                names.isEmpty() && english -> "The middle stays clear. Open Tools for shortcuts."
                names.isEmpty() -> "中间留空。需要时点「工具」。"
                english -> "Only $names stays in the middle. Open Tools for more."
                else -> "中间只放「$names」。其他按钮在「工具」里。"
            }
        }

        fun modeHelp(full: Boolean, simplePin: String?, fullPin: String?, english: Boolean,
                     fullOrder: List<String> = ToolbarChoices.tools(true, fullPin)): String {
            fun tools(mode: Boolean, pin: String?) =
                ToolbarChoices.tools(mode, pin).joinToString(" · ") { ToolbarChoices.title(it, english) }
            val one = tools(false, simplePin)
            val many = fullOrder.joinToString(" · ") { ToolbarChoices.title(it, english) }
            val simple = if (one.isEmpty()) {
                if (english) "Simple keeps the middle clear." else "简洁模式把中间留空。"
            } else {
                if (english) "Simple keeps just $one in the middle." else "简洁模式中间只放「$one」。"
            }
            val expanded = if (many.isEmpty()) {
                if (english) "Full shows key hints and leaves the middle clear." else "完整模式显示按键小字，中间留空。"
            } else if (english) "Full shows key hints and shortcuts in order\n$many" else "完整模式显示按键小字，按钮从左到右排列\n$many"
            val rest = if (english) "Open Tools for any buttons that don’t fit." else "放不下的按钮在「工具」里。"
            val more = if (english) "Find other shortcuts in Tools." else "其他按钮在「工具」里。"
            val gap = if (english) " " else ""
            return if (full) "$expanded\n$rest$gap$simple" else "$simple$gap$more\n$expanded"
        }

        fun allowEnglish(chosen: Boolean, latin: Boolean, mixed: Boolean) = chosen && latin && mixed

        fun englishHelp(chosen: Boolean, latin: Boolean, mixed: Boolean, street: Boolean, examples: Boolean): Pair<String, String>? =
            when {
                !chosen -> null
                !latin && !mixed -> "还需打开「品牌与英文优先」和「小写输入中英混合词」。" to
                    "Turn on Prioritize brands and English and Mixed terms in lowercase."
                !latin -> "还需打开「品牌与英文优先」。" to "Turn on Prioritize brands and English."
                !mixed -> "还需打开「小写输入中英混合词」。" to "Turn on Mixed terms in lowercase."
                street -> "正在优先找路名。关掉「地址优先」后再试英文。" to
                    "Street names take priority. Turn off Prioritize street names to try English here."
                examples -> "试试打 blends。打完 5 到 20 个小写字母，看看第一排有没有想要的英文，点它就能输入。空格仍选第一个词。改好后重新点进输入框。" to
                    "Try blends. Type a word of 5 to 20 lowercase letters. Tap the spelling you want on the first page if it appears. Space still picks the first choice. Reopen the field after changes."
                else -> "打完整英文单词，点选就能输入。空格仍选第一个词。" to
                    "Type a whole English word and tap it. Space still picks the first word."
            }
    }
}
