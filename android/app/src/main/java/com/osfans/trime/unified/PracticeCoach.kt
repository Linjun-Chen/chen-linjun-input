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
    private val canChangeReading: Boolean = false,
    private val canEditDraft: Boolean = false,
) {
    companion object {
        // Starting an empty exercise is a new trial. A draft and an active
        // composition belong to the current trial, even with hidden Pinyin.
        fun startsTrial(draft: CharSequence, composing: Boolean, continuing: Boolean): Boolean =
            !continuing && !composing && draft.isEmpty()

        const val FREE = ""
        const val HELLO = "你好"
        const val METRO = "地铁"
        const val REFINE = "糯米粥"
        const val EXPAND = "数据线"
        const val MIX = "USB接口"
        const val READING = "她们同意了"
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
            if (canChangeReading) add(Sample(READING, "tamentongyile", "tamftsyile"))
            if (canEditDraft) add(Sample(PracticeDraft.GOAL, "", "", latin = false))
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

    // One short title per row. Keep the example together even at larger font sizes.
    fun choices(): List<Pair<String, String>> =
        listOf(FREE to t("自由试打\n保留已写的内容", "Free typing\nKeep your draft")) +
            samples.map { item ->
                if (item.target == PracticeDraft.GOAL) {
                    return@map item.target to t("听写改字\n不用录音 · 试着把他换成她", "Edit a draft\nNo mic · Change 他 to 她")
                }
                val hint = when {
                    item.target == READING -> t("长按换字 · 他、她、它", "Hold to change 他 to 她")
                    item.target == REFINE -> t("简拼 · nmz → nmzh", "Initials · nmz → nmzh")
                    item.target == EXPAND && canExpand -> t("展开候选 · sjxian", "More suggestions · sjxian")
                    item.target == EXPAND -> t("简拼和全拼 · sjxian", "Mixed Pinyin · sjxian")
                    item.target == MIX -> t("中英混输 · " + keys(item), "Mixed · " + keys(item))
                    item.latin -> t("英文键盘", "English keyboard")
                    full -> layout(item) + " · " + keys(item)
                    else -> layout(item)
                }
                item.target to item.target + "\n" + hint
            }

    fun complete(target: String, input: CharSequence): Boolean {
        if (target.isEmpty()) return false
        if (samples.none { it.latin && it.target == target }) return target.contentEquals(input)
        if (input.length !in target.length..(target.length + 1)) return false
        return input.toString().removeSuffix(" ").equals(target, ignoreCase = true)
    }

    // This explicit retry is offered only after committing one of the two
    // known variants, never for partial text or something the user added.
    fun retryReading(target: String, input: CharSequence, composing: Boolean): Boolean =
        canChangeReading && known && target == READING && !composing &&
            ("他们同意了".contentEquals(input) || "它们同意了".contentEquals(input))

    // Only the exercise's exact original and its second offered spelling can
    // be retried. A personal edit needs the normal clear confirmation.
    fun retryDraft(target: String, input: CharSequence, composing: Boolean) =
        canEditDraft && known && target == PracticeDraft.GOAL && !composing &&
            (PracticeDraft.EXAMPLE.contentEquals(input) || "它同意了。".contentEquals(input))

    fun retry(target: String, input: CharSequence, composing: Boolean) =
        retryReading(target, input, composing) || retryDraft(target, input, composing)

    /** Selecting another lesson never consumes unfinished text without a separate decision. */
    fun confirm(current: String, input: CharSequence, replacement: String, composing: Boolean) =
        replacement != FREE && replacement != current && input.isNotEmpty() &&
            (composing || !complete(current, input))

    fun message(target: String, input: CharSequence, composing: Boolean = false): String {
        if (target in continuation) return t("英文  ·  试着输入 $target，再看下一个词", "English  ·  Type $target and check the next word")
        val item = samples.firstOrNull { it.target == target } ?: return ""
        if (target == PracticeDraft.GOAL) {
            return when {
                !composing && complete(target, input) -> t("打对了  ·  $target", "Got it  ·  $target")
                retryDraft(target, input, composing) -> t("点「重试」再打开例稿，换成「她」。", "Tap Retry and reopen the sample. Choose 她.")
                input.isEmpty() -> t("点「打开例稿」，练习把「他」换成「她」。", "Open the sample. Change 他 to 她.")
                else -> t("目标  ·  $target", "Goal  ·  $target")
            }
        }
        val code = keys(item)
        val name = layout(item)
        val match = !composing && complete(target, input)
        val main = when {
            match -> t("打对了  ·  $target", "Got it  ·  $target")
            retryReading(target, input, composing) ->
                t("这次选了「${input[0]}」。点「重试」练习换成「她」。",
                    "You picked ${input[0]}. Tap Retry to practice choosing 她.")
            target == READING ->
                t("打 $code，长按首选，选「她」", "Type $code, hold the first suggestion and choose 她")
            target == EXPAND -> t("打 sjxian，选「$target」", "Type sjxian and pick $target")
            target == REFINE -> t("打 nmz，接着打 h，选「$target」（nmzh）", "Type nmz, add h, then pick $target (nmzh)")
            item.latin -> t("切到英文，打 $code", "Switch to English and type $code")
            else -> t("$name  ·  打 $code，选「$target」", "$name  ·  Type $code and pick $target")
        }
        if (match || !full || !examples || item.latin || retryReading(target, input, composing)) return main
        val tip = when {
            target == READING -> t("也可以直接点「她们同意了」", "Or tap 她们同意了 directly")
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
