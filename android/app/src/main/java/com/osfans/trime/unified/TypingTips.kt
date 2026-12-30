// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** Practice and explanations. Never change a saved preference to resolve a conflict. */
internal object TypingTips {
    enum class LookupStep { PRIVATE, SCHEME, PRIORITY, READY }

    fun lookupStep(fullPinyin: Boolean, latin: Boolean, privateMode: Boolean) = when {
        privateMode -> LookupStep.PRIVATE
        !fullPinyin -> LookupStep.SCHEME
        !latin -> LookupStep.PRIORITY
        else -> LookupStep.READY
    }

    val lookupExamples = listOf(
        "找品牌用 pp。打 pphuawei，点选「华为」或 Huawei。" to
            "For brands, start with pp. Type pphuawei and tap Huawei or 华为.",
        "找地名用 dm。打 dmbeijing 找北京，打 dmde 找德国。" to
            "For places, start with dm. Try dmbeijing for Beijing or dmde for Germany.",
        "记得机场代码也行。打 dmsyx 找三亚凤凰国际机场。" to
            "Airport codes work too. Try dmsyx for Sanya Phoenix International Airport.",
    )

    val streetOrder = listOf(InputOptions.STREET_TAIL, 1, 2, 0)

    fun streetChoiceLabel(mode: Int) = when (mode) {
        InputOptions.STREET_TAIL -> "只在末尾提示" to "Suggest at the end"
        1 -> "路名靠前，保留首选" to "Move up, keep first choice"
        2 -> "路名首选" to "Street name first"
        else -> "关闭" to "Off"
    }

    enum class StreetStep { OFF, FLY, COUNT, READY }
    fun streetStep(mode: Int, fly: Boolean, count: Int) = when {
        mode == 0 -> StreetStep.OFF
        fly -> StreetStep.FLY
        mode == InputOptions.STREET_TAIL && count != 7 -> StreetStep.COUNT
        else -> StreetStep.READY
    }
    fun streetTip(mode: Int, step: StreetStep, examples: Boolean): Pair<String, String>? = when (step) {
        StreetStep.FLY -> "小鹤双拼下不会调整路名顺序。想用这项提示，请切到中文全拼。" to
            "Street suggestions use Full Pinyin. Xiaohe keeps its usual order."
        StreetStep.COUNT -> "末尾提示需要每页显示 7 个词。也可以保留现在的数量，改选「路名靠前，保留首选」。" to
            "Set the list to 7 for a hint at the end, or keep the current size and choose Move up, keep first choice."
        StreetStep.OFF -> if (examples) streets(0) else null
        StreetStep.READY -> when {
            examples -> streets(mode)
            mode == InputOptions.STREET_TAIL -> "每个字打一个首字母。路名可能出现在最后，按空格仍选第一个词。" to
                "Type one initial per character. A street may appear last. Space still picks the first word."
            else -> null
        }
    }

    fun streets(mode: Int): Pair<String, String> = when (mode) {
        InputOptions.STREET_TAIL -> "打 wkl 找「武康路」，看第七个词。没看到就再打一个 u，变成 wklu。前六个词不动，第七个是成语时也保留。空格仍选第一个。无需定位。" to
            "Type wkl for 武康路 and check the seventh suggestion. If missing, add u to make wklu. The first six stay put. An idiom in seventh place stays too. Space picks the first. No location needed."
        1 -> "中文全拼打 wkl 找「武康路」。没看到？加个 u 变成 wklu，或试 wkangl。保留原来的首选。" to
            "In Full Pinyin, type wkl for 武康路. Add u to make wklu, or try wkangl. Your first choice stays put."
        2 -> "打全路名可以排第一。简拼保留前三项。找「武康路」先打 wkl，没看到就试 wklu 或 wukangl。" to
            "A fully typed street can come first. Initials keep your top three. For 武康路 try wkl, then wklu or wukangl."
        else -> "偶尔打路名？选「路名靠前，保留首选」。常用的地址可以存成简写。无需定位。" to
            "For occasional addresses, choose Move up, keep first choice. Save a shortcut for frequent ones. No location needed."
    }

    enum class WordStep { OFF, STREETS, SUBJECTS, SENTENCES, FLY, COUNT, READY }

    fun wordStep(on: Boolean, streets: Int, science: Boolean, sentences: Boolean, count: Int, fly: Boolean) = when {
        !on -> WordStep.OFF
        streets != 0 -> WordStep.STREETS
        !science -> WordStep.SUBJECTS
        !sentences -> WordStep.SENTENCES
        fly -> WordStep.FLY
        count != 7 -> WordStep.COUNT
        else -> WordStep.READY
    }

    // Both layouts use the same order. Only show the preference when initials are usable.
    fun twoLetters(step: WordStep, full: Boolean, examples: Boolean, privateInput: Boolean): Pair<String, String>? {
        if (!examples || privateInput || step != WordStep.READY) return null
        return if (full) {
            "找「体温」，把 ti 和 we 连起来打成 tiwe。找「完成」，打 wch 后接着打 e，变成 wche。" to
                "For 体温, join ti and we to type tiwe. For 完成, start with wch and add e to get wche."
        } else {
            "试试每个字打两个字母，打 tiwe 找「体温」。" to
                "Try two letters per syllable. Type tiwe for 体温."
        }
    }

    fun orderHint(step: WordStep, later: Boolean, full: Boolean, privateInput: Boolean): Pair<String, String>? {
        if (step != WordStep.READY || privateInput) return null
        return when {
            later && full -> "已有 7 个完整的词时，先看原来的词，最多保留前 14 个位置。往后滑找补全词。" to
                "With seven complete choices, keep up to 14 original positions. Swipe for extra matches."
            later -> "先看原来的词。向左滑，找更多词。" to
                "Swipe left past the original choices for more words."
            full -> "接着拼最后一个字，补全词也能排到前面。想保留原来的顺序，就打开这项。" to
                "Keep typing the last syllable for more complete words. Turn this on if you prefer the old order."
            else -> "接着拼最后一个字，优先看完整的词。" to
                "Keep typing the last syllable to see more complete words."
        }
    }

    fun extraWord(on: Boolean, streets: Int, science: Boolean, sentences: Boolean) =
        extraWord(wordStep(on, streets, science, sentences, 7, false), true)

    fun extraWord(step: WordStep, examples: Boolean): Pair<String, String> = when (step) {
        WordStep.OFF -> "打开后，输入每个字的第一个拼音字母，就能找完整的词。" to
            "Type the first letter of each syllable to find a whole word."
        WordStep.STREETS -> "正在优先找路名。想用首字母找普通词，可先关掉上面的「地址优先」。" to
            "To find other words by initials, turn off Prioritize street names above."
        WordStep.SUBJECTS -> "先打开上面的「理科术语简拼」。" to
            "Turn on Science abbreviations above."
        WordStep.SENTENCES -> "在「选字和整句」里打开「更多整句候选」。" to
            "Turn on More sentence choices under Words and sentences."
        WordStep.FLY -> "你正在用小鹤双拼。这个提示只在中文全拼里出现。想继续用双拼，可以保留现在的设置。" to
            "You’re using Xiaohe. This suggestion appears in Full Pinyin only. Keep your settings to stay with Xiaohe."
        WordStep.COUNT -> "在「候选栏」选每页 7 个词，再点「应用改动」。" to
            "Choose 7 words per page in Candidate bar, then tap Apply changes."
        WordStep.READY -> if (examples) {
            "打 kdg 找「快递柜」。没看到想要的词？不用删，接着打最后一个字，或展开找词。\nnmz 加 h 变成 nmzh，点「糯米粥」。\n也可以打 shujufx 找「数据分析」，打 hshetz 找「画蛇添足」。" to
                "Try kdg for 快递柜. Keep typing the last syllable or tap Expand to see more.\nAdd h to nmz for nmzh and pick 糯米粥.\nTry shujufx for 数据分析 or hshetz for 画蛇添足."
        } else {
            "不用删，接着打最后一个字，或展开找词。也可以打全前两个字。" to
                "After the initials, keep typing the last syllable. Tap Expand or spell out the first two syllables."
        }
    }

    /** Advice follows the current switches. It never writes preferences. */
    data class MixedLesson(
        val needed: Pair<String, String>?,
        val samples: List<Pair<String, String>>,
        val reviewStreet: Boolean,
        val reviewEnglish: Boolean,
        val practice: Boolean,
    )

    fun mixedLesson(
        mixed: Boolean, spaced: Boolean, latin: Boolean, englishWord: Boolean,
        first: Boolean, slot: Boolean, completion: Boolean, street: Boolean,
        fly: Boolean, full: Boolean, examples: Boolean,
    ): MixedLesson {
        val needMixed = !mixed && (spaced || first || englishWord)
        val needPriority = !latin && (first || englishWord || slot)
        val needCompletion = TypingPanels.needsCompletions(slot, completion)
        val reviewStreet = englishWord && street && latin && mixed
        val needs = buildList {
            if (needMixed) add("小写输入中英混合词" to "Mixed terms in lowercase")
            if (needPriority) add("品牌与英文优先" to "Prioritize brands and English")
            if (needCompletion) add("优先补全常用英文词" to "Prioritize common English completions")
        }
        val needed = if (needs.isEmpty()) null else {
            val zh = needs.joinToString("、") { "「" + it.first + "」" }
            val en = needs.joinToString(", ") { "“" + it.second + "”" }
            "有些提示还不能用。想用的话，打开$zh。" to
                "To use all the suggestions you selected, turn on $en."
        }
        val practice = mixed && latin
        val samples = buildList {
            if (examples && mixed) {
                val key = if (fly) "usbjpk" else "usbjiek"
                val word = if (spaced) "USB接口 / USB 接口" else "USB接口"
                add("打 usbjk，点选 $word。也可以打 $key。" to "Type usbjk and pick $word. You can also type $key.")
            }
            if (examples && practice && first) add(
                "打 googledt 找「Google地图」。排第一时按空格就能选。" to
                    "Type googledt for Google地图. Press Space if it comes first.")
            if (examples && practice && !first) add(
                "打 aizs，点「AI助手」。有多个意思时，点你想要的词。" to
                    "Type aizs and tap AI助手. If there are several meanings, tap the one you want.")
            if (examples && practice && englishWord && !street) add(
                "不用切到英文，试着打 blends，点选英文单词。" to
                    "Stay on the Chinese keyboard, type blends and tap the English word.")
            if (examples && slot && latin && completion) add(
                "英文键盘打 gove 找 Govee。原来排第七的词可能往后移。" to
                    "In English, type gove for Govee. The old seventh word may move down.")
        }
        return MixedLesson(needed, if (full) samples else samples.take(1),
            reviewStreet, needCompletion, practice && examples)
    }

    data class SentencePanel(
        val note: Pair<String, String>? = null,
        val reply: Pair<String, String>? = null,
        val link: ReplyStep? = null,
        val rank: Pair<String, String>? = null,
    )

    fun sentencePanel(
        on: Boolean,
        local: Boolean,
        mode: EverydayMode,
        step: ReplyStep,
        examples: Boolean,
    ): SentencePanel {
        if (!on) {
            val paused = when {
                local && mode != EverydayMode.OFF -> "常用句提示和整句优选已暂停。" to
                    "Everyday replies and local ranking are paused."
                local -> "整句优选已暂停。" to "Local ranking is paused."
                mode != EverydayMode.OFF -> "常用句提示已暂停。" to "Everyday replies are paused."
                else -> "整句提示已关闭。" to "Sentence suggestions are off."
            }
            return SentencePanel(note = (paused.first + "打开上面的开关就会沿用已保存的设置。自己存的常用语仍能用。") to
                (paused.second + " Turn the switch back on to use the saved settings. Your own phrases still work."))
        }
        val showReply = mode != EverydayMode.OFF && step != ReplyStep.OFF && step != ReplyStep.SENTENCES
        val link = step.takeIf { showReply && it == ReplyStep.COUNT }
        return SentencePanel(
            reply = if (showReply && (examples || link != null || step == ReplyStep.FLY || step == ReplyStep.STREETS)) replyHint(step, examples) else null,
            link = link,
            rank = if (examples && local) "手机会根据正在打的拼音，帮你把更合适的句子排在前面。隐私输入时暂停。" to
                "Your phone ranks sentences using the Pinyin you type. Ranking pauses in private fields." else null,
        )
    }

    // Android selection offsets are UTF-16 offsets. Never expand a blank or
    // stale selection into the entire draft, or split a supplementary character.
    fun practiceText(text: CharSequence, start: Int, end: Int): String? {
        if (text.isBlank()) return null
        if (start == end && (start == -1 || start in 0..text.length)) {
            return text.toString().trim()
        }
        if (start !in 0..text.length || end !in 0..text.length) return null
        val from = minOf(start, end)
        val to = maxOf(start, end)
        fun split(i: Int) = i in 1 until text.length && text[i].isLowSurrogate() && text[i-1].isHighSurrogate()
        if (split(from) || split(to)) return null
        return text.subSequence(from, to).toString().trim().takeIf { it.isNotEmpty() }
    }

    /** One local undo per practice view. Never persisted, copied, or carried to another field. */
    class PracticeUndo {
        private var draft: String? = null
        private var prompt: String? = null

        // Both callbacks can refresh the controls synchronously. A nonempty
        // editor invalidates undo, so stats must see the field already empty.
        fun clear(value: CharSequence, example: String, clearField: () -> Unit, resetStats: () -> Unit) {
            beforeClear(value, example)
            clearField()
            resetStats()
        }

        fun beforeClear(value: CharSequence, example: String) {
            if (value.isEmpty()) return
            draft = value.toString()
            prompt = example
        }

        fun available(current: CharSequence): Boolean {
            if (current.isNotEmpty()) {
                draft = null
                prompt = null
            }
            return draft != null
        }

        fun take(current: CharSequence): Pair<String, String>? {
            if (!available(current)) return null
            val saved = (draft ?: return null) to prompt.orEmpty()
            draft = null
            prompt = null
            return saved
        }
    }

    fun spellingHelp(enabled: Boolean, examples: Boolean): Pair<String, String> = when {
        !enabled && examples -> "纠错已关。末尾多按了一次？如果后面有想要的单词，直接点它。没看到就删掉多按的字母。按空格仍选第一项。" to
            "Spelling suggestions are off. Typed the last letter twice? Tap the word you want if it appears, or delete the extra letter. Space still picks the first choice."
        !enabled -> "纠错已关。点选单词，空格选第一项。" to
            "Spelling suggestions are off. Tap a word. Space picks the first one."
        examples -> "切到英文，试打 softwaree，点 software 改正。原样排在第一项时，看看后面有没有想要的词。按空格仍选第一项。" to
            "In English, type softwaree and tap software to correct it. If your typing appears first, check the next choices. Space still picks the first one."
        else -> "点想要的词，按空格选第一项。" to "Tap the word you want. Space picks the first one."
    }

    data class SpellingExample(
        val prompt: Pair<String, String>,
        val space: String,
        val choices: List<Pair<String, Pair<String, String>>>,
        val next: Pair<String, String>
    )

    /** Fixed examples for the settings screen. Never read an editor or change a preference. */
    fun spellingExample(index: Int, keepTyped: Boolean): SpellingExample = when (index) {
        0 -> SpellingExample(
            "打成了 inputt。试试按空格，再点想要的词。" to "You typed inputt. Try Space, then pick a word.",
            if (keepTyped) "inputt" else "inputting",
            listOf(
                "input" to ("少一个 t" to "One less t"),
                "inputting" to ("补全单词" to "Completed word")
            ),
            "试试英文名字" to "Try a name"
        )
        1 -> SpellingExample(
            "想写 John，打成了 jjohn。试试点名字。" to "You meant John but typed jjohn. Tap the name.",
            "jjohn",
            listOf("John" to ("去掉多按的 j，首字母大写" to "Removed the extra j and capitalized the name")),
            "试试容易混的词" to "Try similar words"
        )
        else -> SpellingExample(
            "打成了 wheather。想说「天气」还是「是否」？" to "You typed wheather. Did you mean weather or whether?",
            "wheather",
            listOf(
                "weather" to ("天气　How’s the weather?" to "How’s the weather?"),
                "whether" to ("是否　I’m not sure whether to go." to "I’m not sure whether to go.")
            ),
            "再试一次空格" to "Try Space again"
        )
    }

    fun repeatedLetterHelp(enabled: Boolean, examples: Boolean): Pair<String, String> = when {
        !enabled -> "空格仍选原来的第一项，纠错建议可以点选。" to
            "Space keeps its usual first choice. Tap a suggestion to correct the spelling."
        examples -> "英文末尾可能多按了一次？试打 inputt。按空格保留 inputt，点 input 纠正，点 inputting 补全。" to
            "Typed an extra letter at the end? Try inputt. Space keeps inputt. Tap input to correct it or inputting to complete it."
        else -> "末尾疑似多按时，按空格保留原样，点选才改。" to
            "If the last letter looks doubled by mistake, Space keeps it. Tap to change it."
    }

    fun completionHelp(enabled: Boolean): Pair<String, String> = if (enabled) {
        "只打了开头？常用单词会排得靠前。" to "Type the first few letters to see common words sooner."
    } else {
        "常用词不再优先，仍然可以选词。" to "You can still pick words, without giving common ones priority."
    }

    fun spacingHelp(enabled: Boolean): Pair<String, String> = if (enabled) {
        "连点 good 和 morning，得到 good morning。" to "Tap good and then morning to get good morning."
    } else {
        "想打 good morning，选完 good 后自己加空格。" to "For good morning, add a space yourself after picking good."
    }

    fun exampleKey(full: Boolean) = if (full) "typing_examples_full" else "typing_examples_simple"

    fun examples(full: Boolean, saved: Boolean?) = saved ?: full

    enum class ReplyStep { OFF, STREETS, SENTENCES, COUNT, FLY, BOOK, TYPE }

    fun replyStep(mode: EverydayMode, streets: Int, sentences: Boolean, count: Int, fly: Boolean) = when {
        mode == EverydayMode.OFF -> ReplyStep.OFF
        !sentences -> ReplyStep.SENTENCES
        count != 7 -> ReplyStep.COUNT
        fly -> ReplyStep.FLY
        streets != 0 -> ReplyStep.STREETS
        mode == EverydayMode.BOOK -> ReplyStep.BOOK
        else -> ReplyStep.TYPE
    }

    fun replyHint(
        mode: EverydayMode,
        streets: Int,
        sentences: Boolean,
        count: Int,
        fly: Boolean,
        examples: Boolean,
    ) = replyHint(replyStep(mode, streets, sentences, count, fly), examples)

    fun replyHint(step: ReplyStep, examples: Boolean): Pair<String, String> = when (step) {
        ReplyStep.OFF -> "已关闭。自己存的常用语还能用。" to
            "Off. Your saved phrases are still available."
        ReplyStep.STREETS -> if (examples)
            "「地址优先」开着也能找词典里的句子。\n试试 wdzlx 或 wandianzailx，点选「晚点再联系」。\n路名优先，不猜新句子。空格仍选第一项。" to
                "With street priority on, listed replies still work.\nTry wdzlx or wandianzailx and tap 晚点再联系.\nStreet names take priority. No guesses. Space picks the first choice."
        else "「地址优先」开着也能用词典。试试 wdzlx 找「晚点再联系」。" to
            "With street priority on, try wdzlx for the listed reply 晚点再联系."
        ReplyStep.SENTENCES -> "先打开「更多整句候选」，打字时才能看到常用句。" to
            "Turn on More sentence choices to see everyday replies."
        ReplyStep.COUNT -> "在「候选栏」选每页 7 个词，应用改动后再试。" to
            "Set Candidate bar to 7 words per page, then apply the change."
        ReplyStep.FLY -> if (examples)
            "小鹤双拼每个字打两个字母。\n试打 wjdmzdlmxi，点选词典里的「晚点再联系」。" to
                "Type two letters per character in Xiaohe.\nTry wjdmzdlmxi and tap the listed reply 晚点再联系."
        else "小鹤双拼每个字打两个字母，点选词典里的句子。" to
            "In Xiaohe, type two letters per character and tap a listed reply."
        ReplyStep.BOOK -> if (examples)
            "只提示词典里的句子，不猜新句子。\n打 wdzlx，或把「晚点再」打全，试 wandianzailx。\n点选「晚点再联系」。空格仍选第一项。" to
                "Only listed replies appear.\nTry wdzlx, or spell out 晚点再 with wandianzailx.\nTap 晚点再联系. Space picks the first choice."
        else "只提示词典里的句子。打 wdzlx 找「晚点再联系」。" to
            "Only listed replies appear. Try wdzlx for 晚点再联系."
        ReplyStep.TYPE -> if (examples)
            "想打「晚点再联系」，试试 wdzlx。\n也可以把几个字打全，剩下的打首字母。\n再 wdzailx · 晚点 wandianzlx · 晚点再 wandianzailx\n点选句子。空格仍选第一项。" to
                "Try wdzlx for 晚点再联系.\nSpell out any part and use initials for the rest.\n再 wdzailx · 晚点 wandianzlx · 晚点再 wandianzailx\nTap the reply. Space picks the first choice."
        else "试试 wdzlx 或 wdzailx，点选「晚点再联系」。" to
            "Try wdzlx or wdzailx and tap 晚点再联系."
    }

    fun replyOrderVisible(step: ReplyStep): Boolean = when (step) {
        ReplyStep.SENTENCES, ReplyStep.COUNT, ReplyStep.OFF -> false
        else -> true
    }

    fun replyOrderTip(
        nearFront: Boolean,
        examples: Boolean,
        step: ReplyStep = ReplyStep.TYPE,
    ): Pair<String, String> = when {
        !examples -> "按空格选第一项，其他句子点一下就能用。" to
            "Space picks the first choice. Tap any other reply to use it."
        !nearFront -> "常用句通常在第七项。按空格仍选第一项。" to
            "Listed replies usually appear seventh. Space still picks the first choice."
        step == ReplyStep.FLY -> "常用句尽量排在第二或第三项。按空格仍选第一项。" to
            "Listed replies can move to second or third. Space still picks the first choice."
        else -> "常用句尽量排在第二或第三项。按空格仍选第一项。\n约时间可以打 mtzsjiudj，点选「明天早上九点见」。" to
            "Listed replies can move to second or third. Space still picks the first choice.\nTry mtzsjiudj and tap 明天早上九点见."
    }

    fun brandHint(first: Boolean, latin: Boolean, mixed: Boolean, slot: Boolean, english: Boolean): Pair<String, String>? {
        val missing = mutableListOf<Pair<String, String>>()
        if ((first || slot) && !latin) missing += "品牌与英文优先" to "Prioritize brands and English"
        if (first && !mixed) missing += "小写输入中英混合词" to "Mixed terms in lowercase"
        if (slot && !english) missing += "优先补全常用英文词" to "Prioritize common English completions"
        if (missing.isEmpty()) return null
        val zh = missing.joinToString("、") { "「" + it.first + "」" }
        val en = missing.joinToString(" and ") { "“" + it.second + "”" }
        return "要用选中的品牌提示，还需打开$zh。" to "To use your selected brand suggestions, turn on $en."
    }
}
