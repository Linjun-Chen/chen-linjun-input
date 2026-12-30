// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** Public exercises only. No editor strings are saved or passed to the engine here. */
internal class PracticeCoach(
    private val scheme: String,
    private val english: Boolean,
    private val full: Boolean,
    private val examples: Boolean,
    private val mixed: Boolean,
    private val canExpand: Boolean = false,
) {
    companion object {
        const val FREE = ""
        const val HELLO = "你好"
        const val METRO = "地铁"
        const val REFINE = "糯米粥"
        const val EXPAND = "数据线"
        const val MIX = "USB接口"
        private val continuation = setOf("thank", "Google", "I like green tea. Do you have green")
    }

    private data class Sample(
        val target: String, val pinyin: String, val fly: String, val initials: String = "",
        val latin: Boolean = fly.isEmpty(),
    )

    private val fly = scheme == "double_pinyin_flypy"
    private val known = fly || scheme == "rime_ice"
    private fun t(zh: String, en: String) = if (english) en else zh

    private val samples = buildList {
        if (known) {
            add(Sample(HELLO, "nihao", "nihc"))
            add(Sample(METRO, "ditie", "ditp"))
            if (!fly) {
                add(Sample(REFINE, "nmzh", "", latin = false))
                add(Sample(EXPAND, "sjxian", "", latin = false))
            }
            add(Sample("明天见", "mingtianjian", "mktmjm"))
            add(Sample("辛苦了", "xinkule", "xbkule", "xkl"))
            add(Sample("生日快乐", "shengrikuaile", "ugrikkle", "srkl"))
            add(Sample("数据分析", "shujufenxi", "uujuffxi", "sjfx"))
            add(Sample("上下文窗口", "shangxiawenchuangkou", "uhxxwfilkz", "sxwck"))
            add(Sample("一帆风顺", "yifanfengshun", "yifjfguy", "yffs"))
            if (mixed) add(Sample(MIX, "usbjiek", "usbjpk"))
            add(Sample("今天天气很好", "jintiantianqihenhao", "jbtmtmqihfhc", "jttqhh"))
        }
        add(Sample("hello", "hello", ""))
        add(Sample("keyboard", "keyboard", ""))
        add(Sample("meeting", "meeting", ""))
    }
    val first get() = if (english || !known) "hello" else HELLO
    fun restore(saved: String?) = when {
        saved == null -> first
        saved in continuation || samples.any { it.target == saved } -> saved
        else -> FREE
    }
    fun next(current: String): String {
        val index = samples.indexOfFirst { it.target == current }
        return if (index == -1) first else samples[(index + 1) % samples.size].target
    }

    private fun keys(item: Sample) = if (fly && !item.latin) item.fly else item.pinyin
    private fun layout(item: Sample) = when {
        item.latin -> t("英文", "English")
        fly -> t("小鹤", "Xiaohe")
        else -> t("全拼", "Pinyin")
    }

    fun choices(): List<Pair<String, String>> = listOf(FREE to t("自由试打", "Free typing")) +
        samples.map { item ->
            val label = if (full && !item.latin) item.target + "   " + keys(item) else item.target
            item.target to (layout(item) + "  ·  " + label)
        }

    fun complete(target: String, input: CharSequence): Boolean {
        if (target.isEmpty()) return false
        if (samples.none { it.latin && it.target == target }) return target.contentEquals(input)
        if (input.length !in target.length..(target.length + 1)) return false
        return input.toString().removeSuffix(" ").equals(target, ignoreCase = true)
    }

    /** Selecting another lesson never consumes unfinished text without a separate decision. */
    fun confirm(current: String, input: CharSequence, replacement: String, composing: Boolean) =
        replacement != FREE && replacement != current && input.isNotEmpty() &&
            (composing || !complete(current, input))

    fun message(target: String, input: CharSequence, composing: Boolean = false): String {
        if (target in continuation) return t("英文  ·  试着输入 $target，再看下一个词", "English  ·  Type $target and check the next word")
        val item = samples.firstOrNull { it.target == target } ?: return ""
        val code = keys(item)
        val name = layout(item)
        val match = !composing && complete(target, input)
        val main = when {
            match -> t("打对了  ·  $target", "Got it  ·  $target")
            target == EXPAND -> t("打 sjxian，选「$target」", "Type sjxian and pick $target")
            target == REFINE -> t("打 nmz，接着打 h，选「$target」（nmzh）", "Type nmz, add h, then pick $target (nmzh)")
            item.latin -> t("切到英文，打 $code", "Switch to English and type $code")
            else -> t("$name  ·  打 $code，选「$target」", "$name  ·  Type $code and pick $target")
        }
        if (match || !full || !examples || item.latin) return main
        val tip = when {
            target == EXPAND && canExpand -> t("也可以打 sjxia，展开找「$target」。没找到就再加 n。", "Try sjxia and tap Expand for $target. If missing, add n.")
            target == REFINE -> t("没找到？展开看看，也可以打全拼 nuomizhou", "Expand the suggestions or type nuomizhou")
            target == EXPAND -> t("也可以打全拼 shujuxian", "You can also type shujuxian")
            target == MIX -> t("用中文键盘，usb 后接 ${code.drop(3)}", "On the Chinese keyboard, follow usb with ${code.drop(3)}")
            fly -> t("每个字打两个字母", "Two letters per character") + "  ·  " + code.chunked(2).joinToString(" ")
            item.initials.isNotEmpty() -> t("也可以只打 ${item.initials}", "Also try ${item.initials}")
            else -> ""
        }
        return if (tip.isEmpty()) main else "$main\n$tip"
    }
}
