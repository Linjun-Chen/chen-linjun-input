// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import java.util.Locale

/** A search result may jump to a setting. Searching must never run the action. */
internal enum class HelpTopic(val zh: String, val en: String) {
    BOOK("存名字和回复，调整选词顺序，或改听错的名字。", "Save names or replies, move words up or correct dictation."),
    ADD("输入想找的词，选几个好记的字母。", "Enter a word and choose letters to bring it up."),
    PRACTICE("试着把一句话填进练习框。最后再决定存不存。", "Try inserting a reply, then decide whether to save it."),
    CHAT("聊天想先选「谢谢」，写文章想选「学校」？点这里试试 xx。", "Try xx for 谢谢 in messages and 学校 when writing. Preview both here."),
    CAPS("在中文全拼里打 api，再点 API。不用切英文。", "Type api in full Pinyin, then tap API. No need to switch keyboards."),
    SPELL("英文打错了？在候选栏里点你想要的写法。", "Mistyped a word? Tap the spelling you want."),
    FIX("填听错的字和正确的名字，先试一句。", "Enter both spellings and try a sentence."),
    SHORTCUTS("选择在哪种键盘显示自己存的简写。", "Choose where your saved shortcuts appear."),
    PHRASE("保存整句话，下次点一下就能填入。", "Save a reply and insert it with a tap."),
    LEARN("把常选的词往前排，或者移除不想要的词。", "Move a word up or remove one you no longer want."),
    START("从启用键盘到试打第一句话。", "Choose the keyboard and try your first message."),
    POSITION("想往上挪？打开悬浮键盘，再拖到顺手的位置。", "Turn on the floating keyboard to move it higher."),
    HEIGHT("调整按键大小和键盘高度。", "Adjust the key size and keyboard height."),
    FONT("放大选字时看到的字。", "Make suggested words easier to read."),
    FEEDBACK("按键声、振动和朗读可以分开关。", "Control sound, vibration and spoken keys separately."),
    DISPLAY("选浅色、深色，或跟着手机切换。", "Choose light, dark or the system theme."),
    PINYIN("只影响键盘上方的拼音，选字照常。", "Show or hide the Pinyin line without changing suggestions."),
    SHORT("长按空格说一句，松手结束。", "Hold Space to speak and release to finish."),
    LONG("设置停顿时是否继续听写。", "Choose whether dictation continues during pauses."),
    REVIEW("短句和长段可以分开选要不要确认。", "Choose when to review short and long dictation."),
    PLACES("找街道、社区或村名，无需定位。", "Find streets and neighborhoods without location access."),
    CLIP("查看剪贴板怎么用和保留多久。", "Manage the clipboard and how long items stay."),
    LANG("切换中文、英文或跟随手机。", "Choose Chinese, English or your phone’s language.");

    companion object {
        private val exampleLetters = Regex("(?<![a-z0-9])(?:api|usb|pdf|cpu)(?![a-z0-9])")

        private val punctuation = Regex("[\\s，。！？、：,.!?:'’\\-]+")
        fun find(query: String): HelpTopic? {
            if (query.isBlank() || query.length > 96) return null
            val q = query.lowercase(Locale.ROOT).replace(punctuation, " ").trim()
            if (q.isEmpty()) return null
            val words = " $q "
            fun has(vararg cues: String) = cues.any { q.contains(it) }
            fun term(vararg cues: String) = cues.any { words.contains(" $it ") }
            val voice = has("语音", "听写", "说话", "识别", "我说的", "口述") || term("voice", "dictation", "speech to text")
            val name = has("名字", "人名", "姓名") || term("name", "names")
            val keyboard = has("键盘", "按键", "陈林君输入法") || term("keyboard", "keys", "chen linjun input", "suishen input")
            val wrong = has("错", "不对", "不准", "写成别的", "成别的字") || term("wrong", "incorrect", "misspells", "misspelled", "never right")
            val typed = has("打不出", "打不来", "打不到", "打错", "打字", "拼音", "敲不出", "输不出", "输入不了") ||
                term("type", "typed", "typing", "pinyin")
            val street = has("路口", "路段", "小路", "街道", "小区", "街巷", "巷子", "胡同") ||
                term("road", "lane", "avenue", "neighborhood")
            val word = name || street || has("店名", "商店名", "公司名", "牌子", "品牌", "路名", "街名", "地名", "新词", "这个词", "生词", "昵称", "词语", "人名") ||
                term("word", "brand", "street", "nickname", "company")
            val add = has("记住", "添加", "加上", "加进", "加到", "收进", "新增", "加一个", "存个", "加个", "存下", "存一个", "存到", "教它", "学会") ||
                term("add", "save", "remember", "teach") || term("put") && term("in here", "in my dictionary", "in the dictionary")
            val absent = has("打不出", "打不来", "打不到", "敲不出", "输不出", "输入不了", "没法输入", "不能输入", "没有这个", "找不到", "搜不到", "选不到", "不认识") ||
                term("missing", "cannot type", "cannot find", "can t type", "can t find", "doesn t know", "can t enter")
            val ranking = has("排得很后", "总排后面", "排在后面", "排最后", "排在最后", "老在后面", "靠前", "排在前", "排前", "最前", "总在后", "优先出现", "挪到前面", "放到第一", "在最后", "太靠后", "排得太后", "排到前", "翻好几页", "翻好多页", "第一个出现", "先出现", "先出来", "排第一", "排第一个", "放最前", "太后面", "到第一位", "挪到第一", "排到最前", "提前显示") ||
                term("move up", "first suggestion", "higher", "too far down", "come before", "appear earlier", "show up first")
            val reply = has("短语", "常用语", "常用句", "回复", "句话", "整句") || term("phrase", "phrases", "reply", "replies", "sentence", "canned response")
            if (has("练一练常用语") || reply && (has("练习", "演示", "带我", "跟着", "试着存", "先试试", "想学", "跟我学", "教我存", "带着我", "练一下", "试试怎么", "教我怎么存", "先练") ||
                    term("practice", "practise", "demo", "walkthrough", "try saving", "step by step", "tutorial", "guide me", "let me try", "show me how", "walk me through"))) return PRACTICE
            val shortcuts = has("简写", "快捷回复", "常用语", "自定义短语") ||
                term("shortcut", "shortcuts", "saved replies", "saved phrases")
            if (shortcuts && !voice && (has("双拼", "小鹤", "全拼", "隐藏", "不显示", "不想显示", "别显示", "在哪种键盘", "关闭", "关掉", "开启", "打开开关", "隐私", "密码框") ||
                    term("flypy", "double pinyin", "full pinyin", "hide", "privacy", "turn off", "turn on", "disable", "enable", "password"))) return SHORTCUTS
            val spelling = name && !typed && (has("写法", "读错", "同音") || term("pronounce", "spell", "spelled"))
            if (spelling && !reply) return FIX
            if (!voice && !has("听错", "听成", "语音词典") && !term("misheard")) {
                // An explicit example about the literal candidate 名字 is different from adding a name.
                if (name && !shortcuts && !street && !add && !reply && !has("我的名字", "这个名字", "人名", "姓名") &&
                    (has("为什么", "怎么", "先出", "排第", "第一个") || term("why", "comes first", "show", "shows")) &&
                    ChatInitials.asksAboutLiteralName(q)) return CHAT
                if (!name && !street && (has("老是要打同一句", "每次都得打同一句", "每次都要打同一句", "少打几个字发整句",
                        "几个字母打一段话", "不想重复打同一句") ||
                    term("keep typing the same thing", "keep typing the same sentence", "type a few letters for a whole sentence",
                        "type the same reply every time"))) return PHRASE
                // A question about the order of words, not sorting conversations or contacts.
                if (!reply && !shortcuts && !name && !street && !add &&
                    !has("聊天记录", "消息记录", "联系人", "聊天列表", "消息列表", "聊天窗口顺序", "发消息的顺序", "置顶聊天") &&
                    !term("chat history", "message history", "contacts", "chat list", "message list", "order of messages") &&
                    (has("聊天", "发消息", "发信息", "发短信", "发微信", "回消息") ||
                        term("chats", "chatting", "chat", "texting", "messages", "messaging", "texts"))) {
                    val writing = has("写东西", "写作", "写文章", "作文", "正文", "写邮件", "写文档", "写笔记", "记笔记", "普通输入框") ||
                        term("writing", "write", "notes", "email", "emails", "documents", "articles")
                    val different = has("分开", "区别", "不同", "各用", "分别", "两套", "不一样", "单独", "各自", "换顺序") ||
                        term("different", "separate", "separately", "independent", "differently", "two orders")
                    val moveWord = ranking || has("放前面", "放在前面", "放最前", "排前面", "排到前", "先选", "先显示", "第一个", "放第一", "先出") ||
                        term("first", "before", "at the front", "on top")
                    if ((writing && different) || (moveWord && ChatInitials.mentionsChatWord(q))) return CHAT
                }
                if (!reply && !shortcuts && !name && !street && !add &&
                    (has("聊天简拼", "聊天常用词", "聊天词排", "聊天时常用的词",
                        "聊天和写作", "写作和聊天", "按输入框调整", "都按聊天习惯", "只在聊天框", "只在聊天时",
                        "写邮件时别用聊天", "写文章时别用聊天", "聊天框和普通", "聊天跟写作", "聊天与写作", "聊天跟写文章") ||
                        term("chat initials", "chat words first", "chat suggestions", "chat and writing",
                            "writing and chat", "only in chats", "only in messages", "chat order", "separate chats") ||
                        ChatInitials.asksAboutOrder(q))) return CHAT
                val abbreviation = has("英文缩写", "大写缩写", "字母缩写", "大写简称", "英文简称") ||
                    term("acronym", "acronyms", "abbreviations", "abbreviation", "initialism", "initials in capitals")
                val examples = exampleLetters.containsMatchIn(q)
                if (abbreviation && add && !reply) return ADD
                if (!reply && !shortcuts && !name && !street && !add &&
                    (abbreviation || (examples && (q in listOf("api", "usb", "pdf", "cpu") || typed || absent || has("怎么打", "打出", "怎么输", "大写", "小写", "不切英文") ||
                        term("capitals", "uppercase", "upper case", "lowercase", "all caps", "all uppercase", "in chinese", "in pinyin"))) ||
                        has("小写变大写", "小写选大写", "用小写打大写", "小写打出大写", "不切英文打大写") ||
                        has("大写") && has("不用切键盘", "不切英文", "不换键盘", "不切换键盘", "不换英文", "不用切英文") ||
                        term("uppercase letters", "capitals", "all caps", "uppercase") && term("in chinese", "in pinyin", "without switching keyboards") ||
                        term("type in lowercase and get capitals", "all caps in pinyin"))) return CAPS
                val collection = has("词典", "字典", "词库") &&
                    has("找", "管理", "编辑", "修改", "进去", "打开", "入口", "哪", "怎么用", "在哪", "查看")
                val both = reply && (has("加的词", "存的词", "词和", "词跟", "和词", "和名字") ||
                    term("words", "names", "dictionary") && term("my", "show", "saved", "manage", "find"))
                val savedDictionary = term("saved dictionary", "my saved words", "my saved dictionary") &&
                    term("open", "see", "where", "view", "manage", "show", "find")
                if (collection && !word && !reply || both || savedDictionary && !reply) return BOOK
                if ((word || has("常用字", "常用的字", "常选的字", "经常打的字", "经常选的字", "字总是排", "字老是排", "常用的词", "常用词", "常选的词", "经常选的词", "常打的词", "常打的字")) &&
                    ranking && !reply) return LEARN
                if (!reply && (has("加词", "添加词", "给词加简写", "加名字", "加人名", "加新词", "加生词") ||
                        word && (absent || add || name && typed && wrong))) return ADD
                if (q in listOf("词典", "字典", "词库", "我的词典", "我的字典", "我的词库", "个人词典", "自定义词典",
                        "dictionary", "my dictionary", "personal dictionary", "custom dictionary") ||
                    !reply && (has("词典", "字典", "词库") && has("在哪", "整理", "管理", "怎么用", "怎么找", "在哪里", "打开", "修改", "我自己", "看看", "看下", "自己的") ||
                        term("my dictionary", "personal dictionary", "custom dictionary") ||
                        term("manage", "organize", "open", "edit", "organise") && term("dictionary", "my words", "my vocabulary", "vocabulary"))) return BOOK
            }
            return when {
                q in listOf("上文", "前文", "上下文", "previous text") || has("听错", "听成", "语音词典", "语音术语", "语音热词") ||
                    term("misheard") || name && (wrong || has("教", "记住", "写法") || term("teach", "spell")) ||
                    voice && (wrong || term("spelling", "correction")) -> FIX
                !voice && has("记住", "记下", "存下", "保存", "留着", "存个", "存整句") &&
                    has("整句", "一句话", "一句问候", "一条问候", "一段问候", "整段回复", "我的回复", "这条回复", "这句回复", "一句回复", "一段回复", "一段话") -> PHRASE
                has("常用语", "常用句", "短语", "快捷回复", "常用回复", "固定回复", "话术", "重复打字", "同一句", "同样的话") ||
                    has("经常发", "常发", "存", "保存", "字母", "每天都", "每天发", "总是发", "每次都", "每次发", "重新敲", "添加", "常说", "常用", "反复") &&
                        has("的话", "句话", "句子", "整句", "地址", "回复", "签名") ||
                    term("phrase", "phrases", "quick replies", "canned response", "text shortcuts") ||
                    term("same thing", "same sentence", "same message") && term("type", "send", "reuse") ||
                    term("letters", "shortcut") && term("message", "response", "answer") ||
                    term("save", "shortcut", "reuse", "keep", "store", "saved") && term("sentence", "reply", "replies", "address", "response") -> PHRASE
                has("练习存一句", "练一练常用语", "跟着存一句") || term("try a reply", "saved reply lesson") -> PRACTICE
                has("简写", "存个回复", "几句话一起存", "字母代替整句", "一句话怎么存") ||
                    term("save a reply", "reply shortcut", "shortcuts for replies") -> PHRASE
                has("换中文", "改成英文", "切换中文", "界面语言") || term("app", "settings") && term("language", "english", "chinese") -> LANG
                !voice && (has("英文纠错", "英文拼错", "拼写纠错", "拼写建议", "打错英文", "多打一个字母", "少打一个字母", "字母打反", "字母打错") ||
                    has("英文", "英语", "单词") && (wrong || has("少打", "多打", "漏打", "纠正", "纠错", "打反")) ||
                    term("typo", "typos", "autocorrect", "spelling", "spelling suggestions", "missed a letter", "extra letter")) -> SPELL
                has("学过的词", "自造词", "自己造的词", "我的词典", "用户词典") ||
                    has("词") && has("靠前", "排在前", "放到第一", "在最后") ||
                    term("learned", "move", "forget") && term("word", "words") || term("own dictionary", "user dictionary") -> LEARN
                keyboard && (has("悬浮", "浮动", "单手", "左手", "右手") ||
                    term("floating", "float", "one handed", "left hand", "right hand")) -> POSITION
                (keyboard || has("输入法", "随身输入")) &&
                    has("刚装好", "刚安装", "第一次打开", "初次打开", "没用过", "装好了怎么", "从哪开始", "怎么开始用", "安装后第一步") -> START
                has("新手", "第一次用", "不会用", "教我怎么用", "默认键盘", "启用键盘", "切换输入法", "初次安装", "没用过这个输入法", "选择输入法", "选择键盘") ||
                    term("get started", "quick start", "first time", "get me started", "start after installing") || keyboard && (has("启用", "刚装", "首次", "第一次打开") ||
                        term("enable", "default", "set up", "setup", "activate", "setting up", "start using")) -> START
                keyboard && (has("别响", "不响", "静音", "安静", "别出声", "别震", "不要响", "声音", "没声音", "关声音", "不出声", "太吵") || term("silent", "quiet", "mute", "click", "clicking", "noise", "sound", "noisy", "loud")) ||
                    term("clicking", "noise", "sound") && term("type", "typing", "keypress") ||
                    has("打字", "按键", "按一个键") && has("咔哒", "响", "出声") ||
                    has("按键音", "打字声音", "震动", "振动", "按键声", "打字别出声") ||
                    term("vibration", "keyboard sound", "mute typing", "key sound") -> FEEDBACK
                has("夜间模式", "黑色", "暗黑", "深色", "浅色", "跟随系统") || term("dark mode", "light mode", "system theme") -> DISPLAY
                has("候选", "选字", "上面的字") && has("太小", "字号", "放大", "看不清") ||
                    term("candidate", "candidates") && term("larger", "bigger", "size", "font") -> FONT
                has("悬浮键盘", "单手", "左手打字", "右手打字") || keyboard && (has("靠下", "太低", "往上", "抬高", "位置", "挪动") ||
                    term("move", "float", "floating", "low", "position")) || term("one handed") -> POSITION
                keyboard && (has("高度", "变大", "大小", "太高", "太小", "变小", "变高", "矮一点", "高一点", "太矮", "增高", "调高", "调大", "调小", "挡住", "占屏") || term("tall", "taller", "bigger", "small", "big", "short", "shorter", "larger", "smaller", "height", "size", "much space", "much room", "shrink")) -> HEIGHT
                has("拼音") && has("隐藏", "藏", "去掉", "关闭", "显示", "上面", "不想", "开", "关", "看不见") ||
                    term("pinyin") && term("hide", "show", "turn off", "turn on", "display", "visible", "remove") -> PINYIN
                has("确认", "再插入", "直接上屏") && (voice || has("长段", "短句", "再插入")) ||
                    term("confirm before", "insert immediately") -> REVIEW
                has("按住说话", "长按空格", "按住空格", "空格语音") || term("hold space", "push to talk") -> SHORT
                has("长段听写", "自动暂停", "一直录音", "不限时") || (voice || has("录音")) && has("时间太短", "自己停", "继续录") ||
                    term("long dictation", "not pause", "time limit") -> LONG
                has("剪贴板", "粘贴板", "复制过的", "复制记录") || term("clipboard", "copied text") -> CLIP
                has("路名", "街道名", "地址优先", "打地名", "村名") || term("street names", "road names") -> PLACES
                else -> null
            }
        }
    }
}
