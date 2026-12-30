// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.text.InputType
import android.view.inputmethod.EditorInfo

internal object ChatInitials {
    data class Example(val code: String, val original: String, val chat: String)

    fun allowed(enabled: Boolean, ordinary: Boolean, privateMode: Boolean, noLearning: Boolean, text: Boolean) =
        enabled && ordinary && !privateMode && !noLearning && text

    // Preferences and runtime results are separate so that restoring a preference
    // never implicitly enables it in a private editor.
    const val OFF = 0
    const val AUTO = 1
    const val ALWAYS = 2
    const val UNCHANGED = 0
    const val WRITING = 1
    const val CONVERSATION = 2

    fun preference(enabled: Boolean, auto: Boolean) = when {
        !enabled -> OFF
        auto -> AUTO
        else -> ALWAYS
    }

    @JvmStatic
    fun orderForEditor(mode: Int, inputType: Int, options: Int, ordinary: Boolean, privateMode: Boolean): Int {
        val noLearning = options and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0
        val text = inputType and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_TEXT
        if (!allowed(mode == AUTO || mode == ALWAYS, ordinary, privateMode, noLearning, text) ||
            inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0) return UNCHANGED
        val kind = inputType and InputType.TYPE_MASK_VARIATION
        when (kind) {
            InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD, InputType.TYPE_TEXT_VARIATION_URI,
            InputType.TYPE_TEXT_VARIATION_FILTER, InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS -> return UNCHANGED
        }
        if (mode == ALWAYS) return CONVERSATION
        if (options and EditorInfo.IME_FLAG_FORCE_ASCII != 0) return UNCHANGED
        val action = options and EditorInfo.IME_MASK_ACTION
        when (action) {
            EditorInfo.IME_ACTION_NONE, EditorInfo.IME_ACTION_UNSPECIFIED,
            EditorInfo.IME_ACTION_SEND, EditorInfo.IME_ACTION_DONE -> Unit
            else -> return UNCHANGED
        }
        return when (kind) {
            InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE -> CONVERSATION
            InputType.TYPE_TEXT_VARIATION_LONG_MESSAGE -> WRITING
            InputType.TYPE_TEXT_VARIATION_NORMAL, InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT ->
                if (action == EditorInfo.IME_ACTION_SEND && options and EditorInfo.IME_FLAG_NO_ENTER_ACTION == 0)
                    CONVERSATION else WRITING
            else -> UNCHANGED
        }
    }

    private val writingCodes = setOf("bg", "bz", "cr", "df", "dy", "ff", "fs", "fx", "gy", "hc", "hy", "jc", "js", "jz", "lj", "lk", "mz", "qz", "rc", "sf", "tc", "wf", "wy", "xs", "yh", "ys", "yz", "zb", "zl", "zq", "zr", "zx", "zz")
    private val writingOnly = setOf("bz", "cr", "dy", "ff", "fs", "fx", "gy", "hy", "jc", "jz", "lk", "qz", "rc", "tc", "wy", "xs", "yh", "ys", "zz")

    fun exampleWord(e: Example, order: Int): String = when (order) {
        WRITING -> if (e.code in writingCodes) e.chat else e.original
        CONVERSATION -> if (e.code !in writingOnly) e.chat else e.original
        else -> e.original
    }

    // Only route questions that name both a known pair and one of its words.
    private val twoLetters = Regex("(?<![a-z])[a-z]{2}(?![a-z])")
    fun asksAboutOrder(q: String): Boolean = twoLetters.findAll(q).any { hit ->
        choices.any { hit.value == it.code && (q.contains(it.original) || q.contains(it.chat)) }
    }

    private val choices by lazy {
        listOf(
            Example("xx", "学校", "谢谢"),
            Example("sd", "上的", "收到"),
            Example("mt", "每天", "明天"),
            Example("hd", "活动", "好的"),
            Example("bc", "保持", "不错"),
            Example("bd", "不得", "不到"),
            Example("bg", "报告", "不过"),
            Example("bh", "保护", "不会"),
            Example("bk", "包括", "不可"),
            Example("bw", "本文", "帮我"),
            Example("by", "不与", "不要"),
            Example("cl", "处理", "出来"),
            Example("cq", "拆迁", "出去"),
            Example("ct", "传统", "餐厅"),
            Example("db", "代表", "都不"),
            Example("df", "豆腐", "地方"),
            Example("fj", "附件", "房间"),
            Example("gs", "公司", "告诉"),
            Example("gt", "共同", "给他"),
            Example("gw", "国外", "给我"),
            Example("hc", "好处", "火车"),
            Example("hj", "环境", "回家"),
            Example("hl", "后来", "好了"),
            Example("hw", "货物", "和我"),
            Example("hx", "核心", "好像"),
            Example("hz", "或者", "孩子"),
            Example("jd", "监督", "觉得"),
            Example("jg", "机构", "几个"),
            Example("js", "精神", "就是"),
            Example("jy", "具有", "建议"),
            Example("kc", "课程", "开车"),
            Example("kf", "开发", "咖啡"),
            Example("kw", "渴望", "看我"),
            Example("lj", "冷静", "了解"),
            Example("mf", "免费", "麻烦"),
            Example("mq", "目前", "母亲"),
            Example("mz", "满足", "名字"),
            Example("ng", "能够", "那个"),
            Example("nn", "牛奶", "你能"),
            Example("ny", "农业", "你有"),
            Example("qc", "汽车", "清楚"),
            Example("ql", "权利", "起来"),
            Example("qn", "去年", "请你"),
            Example("qw", "前往", "请问"),
            Example("sf", "守法", "十分"),
            Example("sn", "三年", "是你"),
            Example("sq", "申请", "事情"),
            Example("sw", "所谓", "是我"),
            Example("td", "土豆", "他的"),
            Example("tg", "通过", "提供"),
            Example("tq", "提前", "天气"),
            Example("wf", "违法", "无法"),
            Example("wn", "为您", "我能"),
            Example("ww", "威望", "为我"),
            Example("wz", "文章", "我在"),
            Example("xl", "系列", "下来"),
            Example("xw", "行为", "希望"),
            Example("yb", "有不", "也不"),
            Example("yc", "用车", "一次"),
            Example("yd", "应当", "一点"),
            Example("yf", "依法", "衣服"),
            Example("yj", "以及", "已经"),
            Example("yt", "一条", "一天"),
            Example("yz", "院长", "一直"),
            Example("zb", "招标", "准备"),
            Example("zc", "支持", "这次"),
            Example("zd", "制度", "知道"),
            Example("zl", "专利", "这里"),
            Example("zq", "债券", "之前"),
            Example("zr", "责任", "自然"),
            Example("zs", "只是", "这是"),
            Example("zt", "状态", "昨天"),
            Example("zx", "执行", "这些"),
            Example("zy", "资源", "这样"),
            Example("bz", "标注", "帮助"),
            Example("cr", "插入", "承认"),
            Example("dy", "对于", "第一"),
            Example("ff", "非法", "方法"),
            Example("fs", "方式", "发生"),
            Example("fx", "分享", "发现"),
            Example("gy", "关于", "公园"),
            Example("hy", "行业", "会议"),
            Example("jc", "轿车", "经常"),
            Example("jz", "戒指", "建筑"),
            Example("lk", "来看", "离开"),
            Example("qz", "欺诈", "其中"),
            Example("rc", "人才", "如此"),
            Example("tc", "提出", "通常"),
            Example("wy", "万元", "唯一"),
            Example("xs", "协商", "学生"),
            Example("yh", "用户", "银行"),
            Example("ys", "以上", "也是"),
            Example("zz", "作者", "组织"),
        )
    }

    data class Draft(val text: String = "", val code: String = "")

    // Only offer a prefill on an exact match. A prefix is still a search.
    fun pairFor(query: String): Example? {
        val text = query.trim()
        if (text.length !in 2..8 || text.any { it.isISOControl() }) return null
        return choices.firstOrNull { it.code.equals(text, ignoreCase = true) || text == it.original || text == it.chat }
    }

    fun mentionsChatWord(query: String): Boolean =
        choices.any { it.code !in writingOnly && query.contains(it.chat) }

    private val literalNameOrder = Regex("(?:第一个|首选|最先|排第一|排在第一|第一位|最前面)(?:出现|出来|显示)?(?:的)?(?:就是|是|为)?")

    fun asksAboutLiteralName(query: String): Boolean {
        val literal = pairFor("名字") ?: return false
        val start = twoLetters.findAll(query).firstOrNull { it.value == literal.code } ?: return false
        val rest = query.substring(start.range.last + 1).trimStart()
        val before = rest.substringBefore("名字", missingDelimiterValue = "-").trim()
        return literalNameOrder.matches(before) || before in listOf("", "先出来", "先出", "怎么是", "为什么是", "是", "show", "shows", "give", "gives")
    }

    fun draft(query: String): Draft {
        val raw = query.trim()
        if (raw.isEmpty() || raw.startsWith("#") || raw.length > 128 || raw.any { it.isISOControl() }) return Draft()
        val code = PhraseTools.shortcut(raw, null)
        val row = choices.firstOrNull { code == it.code || raw == it.original || raw == it.chat }
        if (row != null) return Draft(if (raw == row.original) raw else row.chat, row.code)
        if (PhraseTools.validNewShortcut(code)) return Draft(code = code)
        if (raw.any { it in '一'..'鿿' }) return Draft(text = raw)
        return Draft()
    }

    fun lookup(query: String): List<Example> {
        val raw = query.trim().lowercase(java.util.Locale.ROOT)
        return choices.filter { it.code.startsWith(raw) || it.original.contains(raw) || it.chat.contains(raw) }
            .take(4)
    }
}
