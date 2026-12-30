// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import java.text.Normalizer
import java.util.Locale

internal enum class GuideTask(
    val zh: String, val en: String,
    val toZh: String, val toEn: String,
    val tipZh: String, val tipEn: String,
) {
    START(
        "第一次用，怎么打出第一个词？",
        "How do I start typing?",
        "键盘 → 新手指南",
        "Keyboard → Quick start",
        "按提示在手机上启用并选择陈林君输入法。点回「试打」，用中文全拼打 nihao，再点「你好」。",
        "Follow the steps to enable and select Chen Linjun Input. In Practice, choose Full Pinyin, type nihao and tap 你好.",
    ),
    SIMPLE(
        "上面的按钮太多了",
        "I want fewer buttons",
        "键盘 → 键盘模式 → 简洁",
        "Keyboard → Keyboard mode → Simple",
        "选「简洁」，再点「放在键盘上方」选「中间留空」。点「工具」就能用常用语和剪贴板。切换中英文请点「更多工具」。",
        "Choose Simple, then Pin to the toolbar and Leave empty. Find Phrases and Clipboard in Tools. Tap More tools to switch languages.",
    ),
    FULL(
        "剪贴板、编辑和表情去哪了？",
        "Where are Clipboard, Edit and Emoji?",
        "键盘 → 键盘模式 → 完整",
        "Keyboard → Keyboard mode → Full",
        "打开「工具」可用常用语、剪贴板和编辑。点「更多工具」切换中文拼音或英文联想。点「放在键盘上方」可以固定常用按钮。",
        "Open Tools for phrases, clipboard and editing. Tap More tools for Chinese Pinyin or English suggestions. Use Pin to the toolbar for a favorite.",
    ),
    PIN(
        "把常用语放在键盘上方",
        "Pin Phrases to the toolbar",
        "键盘 → 放在键盘上方",
        "Keyboard → Pin to the toolbar",
        "简洁模式点一下就能换按钮，也可以选「中间留空」。完整模式勾选按钮，点箭头调顺序，长按 ↑ 排第一。试好再保存。两种模式分开记，改完都能在当前页撤销。",
        "In Simple, tap one button or Leave empty. In Full, check buttons and use the arrows to reorder them. Hold ↑ to move first, then tap Save. Each mode has its own layout. You can undo the last change here.",
    ),
    SPELLING(
        "英文单词打错了怎么办？",
        "What if I mistype an English word?",
        "键盘 → 打字和选词 → ${TypingArea.ENGLISH.zh} → 练习选对英文单词",
        "Keyboard → Typing → ${TypingArea.ENGLISH.en} → Practice picking a spelling",
        "切到英文。比如想说「天气」却打了 wheather，看到 weather 就点它。想说「是否」就选 whether。想保留原样就点原词。",
        "Switch to English. If you typed wheather, tap weather for a sunny day or whether for a choice. Tap your original spelling to keep it.",
    ),
    PINYIN(
        "不想看到正在打的拼音",
        "Hide the Pinyin above the keys",
        "键盘 → 在键盘上方显示拼音",
        "Keyboard → Show Pinyin above the keyboard",
        "关掉这一项。仍然可以打拼音、选汉字。想再看到字母就打开它。",
        "Turn this off. You can still type Pinyin and pick Chinese words. Turn it on to see the letters again.",
    ),
    FONT(
        "选字的时候看不清",
        "Make suggested words easier to read",
        "外观 → 尺寸 → 候选字号",
        "Theme → Size → Candidate text size",
        "这里的「候选」就是让你点选的字词。看着预览调大一点，键盘高度不变。",
        "“Candidates” are the words you can tap. Check the preview as you increase the size. Keyboard height stays the same.",
    ),
    DARK(
        "晚上想自动换深色",
        "Use dark mode at night",
        "外观 → 主题 → 显示模式 → 跟随系统",
        "Theme → Display mode → Follow system",
        "手机变成深色时，键盘也跟着变。喜欢一直用深色就选「深色」。",
        "The keyboard follows the phone’s appearance. Pick Dark to keep it dark all day.",
    ),
    LANG(
        "想换菜单语言",
        "Change the language of menus",
        "高级 → 界面语言与隐私 → 界面语言",
        "Advanced → App language and privacy → App language",
        "选简体中文、English 或跟随系统。照样能打中文和英文。",
        "Choose 简体中文, English or Device language. You can still type in both languages.",
    ),
    LOOKUP(
        "知道词，但不会打",
        "I know the word but not the letters",
        "键盘 → 我的词典 → 查一个词怎么打",
        "Keyboard → My dictionary → How do I type this word?",
        "搜「地图」，点「Google地图」看怎么打。也能搜 地图 Google 或 googledt。中文词试试搜「快递柜」，看每个字怎么打，再用 kdg 试一次。没找到就点「自己加一个词」。想保留空格？勾选「存简写时用…」，再点「给这个词设简写」。",
        "Try 地图 and tap Google地图 to see the letters. You can also search for 地图 Google or googledt. Try 快递柜 for the Chinese initials kdg. If your word is missing, tap Add my own word. To keep spaces, check “Save the shortcut as…” and tap “Choose my own shortcut”.",
    ),
    NAME(
        "人名或店名总打不出",
        "Save a name or local shop",
        "键盘 → 我的词典 → 加一个名字或词",
        "Keyboard → My dictionary → Add a name or word",
        "写一次名字，给它几个好记的字母。比如「小舟」用 xz。保存后点「应用简写」，重新点进输入框试试。",
        "Enter the name and letters you remember, like xz for 小舟. Save, tap Apply shortcuts and reopen the text field.",
    ),
    WRITE(
        "每天都要打同一句",
        "Reuse a reply I type every day",
        "键盘 → 我的常用语 → 自己写一句",
        "Keyboard → My phrases → Write a reply",
        "写好后保存，聊天时去「工具 → 常用语」点它。也可以给「我在路上」填 wzls，保存后再点「应用简写」。",
        "Save a reply and pick it from Tools → Phrases. To use letters, try omw for “On my way”, save and tap Apply shortcuts.",
    ),
    IMPORT(
        "想一次存很多句",
        "Save several replies together",
        "键盘 → 我的常用语 → 更多选项",
        "Keyboard → My phrases → More options",
        "点「一次添加多句」，每行写一句。想一起存字母，点「带简写一起添加」。保存后点「应用简写」。",
        "Tap Add several replies and put one reply on each line. To include letters, tap Add replies with shortcuts. Save, then tap Apply shortcuts.",
    ),
    MISSING(
        "存过的简写找不到了",
        "My shortcut is missing",
        "键盘 → 我的常用语 → 试试我的简写",
        "Keyboard → My phrases → Try my shortcuts",
        "同一句出现两次？选自己的简写。标有「还要选」的只写了一部分。没找到？先试简写，再检查用的键盘。保存改动后点「应用简写」。隐私模式和密码框会隐藏简写。",
        "Same reply twice? Pick your shortcut. “Pick more” covers only part of what you typed. If a shortcut is missing, try the letters and check the keyboard. Save and apply any changes. Private mode and passwords hide shortcuts.",
    ),
    EDIT(
        "想改掉一句话",
        "Edit or remove a saved reply",
        "键盘 → 我的常用语 → 查找、修改或删除",
        "Keyboard → My phrases → Find, edit or delete",
        "点开那句话再改。如果想保留原句，先回到「我的常用语」选「照着旧句写一句」。改了简写记得应用。",
        "Tap the reply to edit it. To keep the original too, choose Use a reply as a starting point in My phrases. Apply any shortcut changes.",
    ),
    BRAND(
        "空格选错了品牌名",
        "Space picks the wrong brand",
        "键盘 → 打字和选词 → ${TypingArea.MIXED.zh} → 完整品牌词排第一",
        "Keyboard → Typing → ${TypingArea.MIXED.en} → Show mixed brand names first",
        "想保留原来的第一个词就关掉。想把能确定的品牌词放第一，要同时打开「品牌与英文优先」和「小写输入中英混合词」。重新点进输入框。共用字母时请点选。",
        "Turn it off to keep the usual first word. To prefer clear matches, also enable Prioritize brands and English and Mixed terms in lowercase. Reopen the field. Tap when several names share the same letters.",
    ),
    STREET(
        "经常找不到路名",
        "Show street names earlier",
        "键盘 → 打字和选词 → ${TypingArea.STREETS.zh} → 地址优先",
        "Keyboard → Typing → ${TypingArea.STREETS.en} → Prioritize street names",
        "中文全拼打 wkl，看看最后有没有「武康路」。没看到就加个 u，变成 wklu。也可以试 wukl、wkangl 或 wukangl。经常打路名可以选「路名靠前，保留首选」。",
        "In Full Pinyin, type wkl and look for 武康路 at the end. If missing, add u to make wklu. Also try wukl, wkangl or wukangl. For frequent use choose Move up, keep first choice.",
    ),
    PUNCT(
        "数字和符号在哪儿？",
        "How do I type numbers and symbols?",
        "键盘 → 编辑和剪贴板 → 数字与符号",
        "Keyboard → Edit and paste → Numbers & symbols",
        "打字时直接点左下角「123」。想换上排的标点，在这个设置里找「上排使用英文标点」。",
        "Tap 123 at the bottom left while typing. To change punctuation on the top row, look for Use English punctuation on top.",
    ),
    UNDO(
        "想一把删掉，还能撤回",
        "Clear a draft and undo it",
        "键盘 → 编辑和剪贴板 → 长按退格 → 上滑清空",
        "Keyboard → Edit and paste → Hold Backspace → Swipe up to clear",
        "先在「试打」里写几个字。按住删除键，滑到「清空输入框」再松手，点键盘上面的撤销。想一直删一个字就选「连续删除」。",
        "Try this in Practice. Hold Backspace, slide to Clear field and release. Tap Undo above the keys to bring the draft back. Choose Repeat Backspace for one letter at a time.",
    ),
    REVIEW(
        "说短句直接写入，长段先让我改",
        "Review long dictation but insert short speech right away",
        "语音 → 识别后怎么写入",
        "Voice → After transcription",
        "关「短句写入前确认」，开「长段写入前确认」。短句长按空格，长段点麦克风。两项可以分开改。",
        "Turn off Confirm short dictation and turn on Confirm long dictation. Hold Space for a short phrase or tap the microphone for longer speech. You can change either setting.",
    ),
    BACKGROUND(
        "收起键盘还想继续说",
        "Keep speaking after closing the keyboard",
        "语音 → 长段听写 → 收起键盘后继续听写",
        "Voice → Long dictation → Keep dictating when the keyboard closes",
        "打开这项，按手机提示允许通知。可从通知暂停、继续或完成。回来时先点到要输入的位置，再插入。",
        "Turn it on and allow notifications when asked. Pause, resume or finish from the notification. Return to the right text field before inserting the draft.",
    ),
    MISHEARD(
        "语音总写错我的名字",
        "Dictation keeps getting a name wrong",
        "键盘 → 我的词典 → 改听错的名字",
        "Keyboard → My dictionary → Fix a misheard name",
        "把听错和正确的写法都填上，先点「试试效果」。下次说完点「整理」，检查改动再用。",
        "Enter both spellings and tap Try it first. Tap Format after dictation to review the changes.",
    ),
    BACKUP(
        "换手机时怎么带走常用语？",
        "Take my phrases to a new phone",
        "键盘 → 我的常用语 → 更多选项 → 备份或从文件添加",
        "Keyboard → My phrases → More options → Back up or add from a file",
        "平时同步的是学过的词。常用语要另存一份备份，再在新手机从文件添加。文件能直接看到原文，请保管好。",
        "Regular sync covers words you’ve learned. Back up your saved replies separately, then add the file on your new phone. Keep the plain text private.",
    ),
    ENGLISH(
        "想让英文单词早点出现",
        "Suggest English words as I type",
        "键盘 → 打字和选词 → ${TypingArea.ENGLISH.zh} → 优先补全常用英文词",
        "Keyboard → Typing → ${TypingArea.ENGLISH.en} → Prioritize common English completions",
        "打开后重新点进输入框。切到英文，先打单词开头，看到想要的完整单词就点它。常打品牌名也可以打开「品牌与英文优先」。",
        "Turn this on, reopen the text field and switch to English. Type the first few letters and tap the word you want. You can also turn on Prioritize brands and English.",
    ),
    RANK(
        "想让常用词往前排",
        "Move a word I use higher up",
        "键盘 → 我的词典 → 让常用的词排前面",
        "Keyboard → My dictionary → Move a word up",
        "选中键盘学过的词，点「更常用」。还没学过的名字，可以用「加一个名字或词」给它几个好记的字母。",
        "Pick a word the keyboard has learned and increase its priority. For a new name, try Add a name or word and choose your own letters.",
    ),
    HAND(
        "一只手够不到另一边",
        "I can’t reach all the keys",
        "外观 → 键盘位置 → 单手模式",
        "Theme → Keyboard position → One-handed mode",
        "按你拿手机的手选一边。不习惯就回来关掉单手模式。",
        "Choose the side that matches the hand holding the phone. Return here to turn it off.",
    ),
    QUIET(
        "想让键盘安静一点",
        "Keep the keyboard quiet",
        "外观 → 按键反馈与朗读",
        "Theme → Key feedback and speech",
        "关掉「按键音」「朗读按键」和「朗读上屏内容」。不想震动也可以关掉「按键振动」。",
        "Turn off Key sound, Speak key presses and Speak inserted text. You can also turn off Key vibration.",
    ),
    REPLIES(
        "只打首字母，怎么提示整句？",
        "Suggest sentences from initials",
        "键盘 → 打字和选词 → ${TypingArea.WORDS.zh} → 打字时提示常用句",
        "Keyboard → Typing → ${TypingArea.WORDS.en} → Suggest everyday replies",
        "打「晚点再联系」，用 wdzlx。想把几个字打全，也可以用 wdzailx、wandianzlx 或 wandianzailx。开着「地址优先」也能用。选「只用词典」就不会猜新句子。要固定自己的说法，请在「我的常用语」保存。",
        "Try wdzlx for 晚点再联系. You can also type wdzailx, wandianzlx or wandianzailx with street priority on. Choose Dictionary only to skip guesses. Save your own wording in My phrases.",
    ),
    PRIORITY(
        "双拼想按空格填入常用语",
        "Use Space for a saved reply in Flypy",
        "键盘 → 我的常用语 → 在哪种键盘显示简写 → 小鹤双拼 → 简写排第一",
        "Keyboard → My phrases → Where shortcuts appear → Flypy → Put my shortcuts first",
        "先打开「小鹤双拼」，再打开「简写排第一」。重新点进输入框，打完简写，核对第一项再按空格。想保留原来的第一个词，关掉「简写排第一」，点选常用语即可。",
        "Turn on Flypy, then Put my shortcuts first. Reopen the text field, type the whole shortcut and check the first choice before pressing Space. To keep the usual first word, turn the second switch off and tap your reply.",
    ),
}

/** Local, read-only matches. Only offer a destination. Never execute a setting. */
internal object ProblemGuide {
    private val separators = Regex("[^\\p{L}\\p{N}]+")
    private fun normalized(text: String) = Normalizer.normalize(text, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT).replace(separators, " ").trim()

    private val headings = GuideTask.values().flatMap {
        listOf(normalized(it.zh) to it, normalized(it.en) to it)
    }.toMap()

    // Only match a short label by itself. For example, "new phone case"
    // must not open help for transferring saved replies.
    private val shortLabels = listOf(
        GuideTask.START to "启用输入法|我要打字|刚装好|怎么开始|新手教程|quick start|beginner|start typing|enable keyboard",
        GuideTask.SPELLING to "英文打错了|英文纠错|英文拼写纠错|拼错英文|英文拼错|英文拼错了|英文单词打错|英文拼写|字母打反了|英文多按了一次|英文多打一个字母|英文多打了一个字母|英文重复字母|重复按了字母|double typed letter|extra letter|repeated letter|typo|typos|spelling correction|english spelling|fix spelling|spelling mistakes|misspelled word",
        GuideTask.PIN to "放在键盘上方|键盘上方的按钮|固定按钮|工具栏按钮|固定常用语|常用语放上面|常用语按钮|常驻按钮|快捷按钮|隐藏表情按钮|隐藏剪贴板按钮|工具栏顺序|自选工具栏|撤销按钮排序|工具栏改错了|重做按钮排序|撤销工具栏改动|还原工具栏|redo toolbar|undo toolbar|按钮排序|工具栏排序|调整工具栏|toolbar order|reorder toolbar|hide emoji button|customize toolbar|pin phrases|pin a button|pin button|toolbar button|toolbar buttons|unpin|pin clipboard",
        GuideTask.SIMPLE to "按钮太多|功能太多|简洁模式|剪接模式|精简模式|简洁键盘|隐藏工具|fewer buttons|simple|too many buttons|simplify keyboard",
        GuideTask.FULL to "完整模式|完整键盘|切换到完整|切换到完整模式|切到完整模式|开启完整模式|怎么用完整模式|键盘上显示更多按钮|full mode|full keyboard|use full mode|switch to full|show more buttons|more toolbar buttons",
        GuideTask.PINYIN to "拼音栏|不要拼音|拼音不显示|隐藏拼音|hide pinyin|hide spelling|show pinyin",
        GuideTask.FONT to "字太小|选字太小|放大字体|字太大|看不清字|font size|tiny letters|bigger words|small text",
        GuideTask.DARK to "跟随系统颜色|深色模式|暗黑模式|夜间模式|dark mode|night mode|dark theme",
        GuideTask.LANG to "改成英文|改成中文|换成中文|换成英文|切换界面语言|设置语言|change app language|switch language|english menus|chinese menus",
        GuideTask.LOOKUP to "词库|查一个词|反查|查字典|怎么打这个词|查简写|查拼法|look up spelling|lookup|find spelling|mixed names|查首字母|查中文词|查拼音|中文词典|专业词怎么打|chinese initials|word initials|中英空格|带空格|中英文空格|mixed spacing|words with spaces",
        GuideTask.NAME to "加词|存词|人名|公司名|店名|加个名字|添加词条|录入词语|add word|add name|add a word|save a name",
        GuideTask.WRITE to "自定义短语|加短语|快捷回复|存一句|添加常用语|保存一句话|新建常用语|custom phrase|save a reply|save phrase|canned reply",
        GuideTask.IMPORT to "批量导入|批量添加|一次加多句|一次存几句|从文件添加|导入常用语|导入短语|import replies|add several|import phrases|bulk import",
        GuideTask.MISSING to "同一个词出现两次|两个一样的词|选完多一个字|简写多了一个字|还要选|same word twice|pick more|extra letter after shortcut|简写没出来|简写不见了|简写没反应|简写没用|找不到简写|shortcut missing|missing shortcut|lost shortcuts",
        GuideTask.EDIT to "修改短语|删除短语|修改简写|修改常用语|管理简写|edit shortcut|edit phrase|edit replies",
        GuideTask.BRAND to "品牌优先|品牌名|品牌补全|品牌首选|brand first|brand names|brand suggestions",
        GuideTask.STREET to "只在末尾提示|末尾提示|关闭路名提示|路名提示|street hint|suggest at the end|路名简拼|路名首字母|街道简拼|找一条路|路名搜不到|路名找不到|路名第一个字打全|路名第二个字打全|路名补拼|路名最后一个字打全|路名补最后一个字|street ending|street final syllable|street spelling|street second syllable|street shorthand|street abbreviation|road initials|find a street|路名怎么打|存一个常用路名|路名只打首字母|街道只打几个字母|save a street|save a street name|street initials|road shortcut|街道|路名|街巷|地址优先|街道名|路名靠前|street names|street|roads|road names|street priority",
        GuideTask.PUNCT to "数字键盘|数字|符号|标点符号|number pad|numeric keyboard|symbols|punctuation",
        GuideTask.UNDO to "全部删除|清空输入框|一键删除|撤回清空|undo delete|undo clear|clear all",
        GuideTask.REVIEW to "先确认|语音确认|直接写入|语音直接出字|写入前确认|review dictation|confirm before inserting|insert directly",
        GuideTask.BACKGROUND to "长段听写|持续听写|后台录音|继续听写|keep listening|long dictation|background dictation",
        GuideTask.MISHEARD to "语音听错名字|听错名字|识别错误|听写纠错|语音纠错|misheard name|fix dictation|dictation mistakes",
        GuideTask.BACKUP to "换手机|换机|换新手机|新手机|导出常用语|常用语备份|导出短语|new phone|change phones|move replies|back up replies",
        GuideTask.ENGLISH to "英文联想|英语自动补全|英文提示|英文补全|english suggestions|english autocomplete|english completion",
        GuideTask.RANK to "词频|排前面|调整词序|让词靠前|词语排序|word order|word priority|word frequency|move up",
        GuideTask.HAND to "单手键盘|单手模式|左手|右手|left hand|right hand|one handed|one hand",
        GuideTask.QUIET to "静音|关闭声音|不想震动|关闭震动|关闭按键音|mute|silent|key sounds|vibration|sound off",
        GuideTask.PRIORITY to "简写排第一|双拼简写|简写优先|双拼空格|空格填入|flypy shortcut first|flypy shortcuts first|use space for shortcuts",
    ).flatMap { (task, labels) -> labels.split('|').map { normalized(it) to task } }.toMap()

    fun resolve(query: String): GuideTask? {
        if (query.length > 96 || query.isBlank()) return null
        val key = normalized(query)
        if (key.isEmpty()) return null
        headings[key]?.let { return it }
        shortLabels[key]?.let { return it }
        val words = " $key "
        val han = key.replace(" ", "")
        fun has(vararg cues: String) = cues.any {
            if (it[0] in 'a'..'z') words.contains(" $it ") else han.contains(it)
        }
        val reply = has("常用语", "自定义短语", "回复", "几句", "多句", "短语", "整句", "一句话", "一段话",
            "phrases", "phrase", "replies", "reply", "message", "messages", "responses")
        val shortcut = has("简写", "快捷短语", "缩写", "快捷词", "shortcut", "shortcuts", "abbreviation")
        val name = has("名字", "姓名", "昵称", "称呼", "名称", "人名", "店名", "地名", "品牌", "牌子", "路名", "新词",
            "name", "names", "nickname", "brand", "shop", "street")
        val priority = has("靠前", "优先", "排前", "排在前", "排到前", "放前", "往前放", "提前显示", "排在最前", "第一", "首选", "往前", "置顶",
            "first", "top", "earlier", "higher", "priority", "move up", "prioritize")
        val talk = has("语音", "听写", "长段", "短句", "说完", "麦克风", "说话", "录音",
            "dictation", "dictating", "voice", "speech", "speaking", "microphone", "recording")
        return when {
            (reply || shortcut) && has("备份", "换手机", "换机", "新手机", "迁移", "导出", "恢复", "带走",
                "back up", "backup", "restore", "export", "new phone", "transfer") -> GuideTask.BACKUP
            has("听错", "误听", "misheard") || talk && has("不准", "写错", "认错", "错字", "错了",
                "错词", "纠正", "改错", "wrong", "misspelled", "misspells", "misunderstood") -> GuideTask.MISHEARD
            has("继续听", "接着说", "继续说", "后台听写", "keep dictating") ||
                talk && has("后台", "收起", "隐藏", "键盘关", "离开输入框", "background", "hides", "hidden", "closes", "closing") -> GuideTask.BACKGROUND
            talk && has("确认", "直接", "先看", "先改", "修改", "编辑", "直出", "预览", "写入", "插入", "review",
                "directly", "insert", "immediately", "check", "edit", "confirm", "preview", "confirmation", "before sending") -> GuideTask.REVIEW
            !talk && !shortcut && has("常用语", "短语", "剪贴板", "表情", "编辑", "按钮", "工具栏",
                "phrases", "phrase", "replies", "clipboard", "emoji", "edit", "button", "toolbar") &&
                has("固定", "放上面", "放在上面", "放在键盘上", "放到键盘上", "放到上面", "钉在", "放上方", "放到顶部",
                    "pin", "pinned", "unpin", "pinning", "on my toolbar", "on the toolbar") -> GuideTask.PIN
            !talk && !shortcut && !reply && (has("英文", "英语", "字母", "单词", "english") &&
                has("打错", "打反", "多打", "少打", "拼错", "拼写", "纠错", "漏打", "misspelled", "misspelt", "typo", "typos",
                    "misspell", "mistyped", "spelling") || has("打反字母", "spelling mistake", "typing mistakes", "fix spelling")) -> GuideTask.SPELLING
            !talk && !shortcut && !name && (has("常用句靠前", "常用句排前", "常用句太靠后", "常用句放后面",
                "常用句原来的顺序", "常用句排到前面", "show replies earlier", "show listed replies earlier", "replies too far back",
                "打字时提示常用句", "不想让键盘猜", "别猜整句", "关闭整句联想",
                "只用词典", "词典和组句", "也可以猜一句", "wdzailx", "wandianzlx", "wandianzailx", "allow guesses", "guess sentences", "suggest everyday replies", "dictionary only") ||
                has("首字母", "几个字母", "补拼", "一个字打全", "两个字打全", "补打两个字", "三个字打全", "打全几个字", "spell out three syllables", "initials", "spell out one syllable", "spell out two syllables") && has("整句", "一句话", "句子", "组句", "sentences", "sentence") &&
                !has("保存", "自定义", "存下", "添加", "save", "my own")) -> GuideTask.REPLIES
            has("撤销", "一键清空", "上滑清空", "删光", "清空输入框", "全部删除", "撤回删除", "undo", "clear draft", "clear all", "clear field") -> GuideTask.UNDO
            has("同一个词出现两次", "两个一样的词", "选完多一个字", "简写多了一个字",
                "same word twice", "extra letter after shortcut") -> GuideTask.MISSING
            has("街道", "街巷", "路名", "street name", "road name") &&
                has("首字母", "怎么打", "只打", "加一个", "存", "initials", "how to type", "save") -> GuideTask.STREET
            has("带空格的词", "中英文之间加空格", "中英之间加空格", "space between chinese and english", "spaces between chinese and english") ||
                has("查首字母", "查中文词", "中文词典", "查拼音", "chinese initials", "word initials") ||
                has("查词", "查一个词", "怎么拼", "拼法", "怎么打出", "词怎么打", "不会拼", "look up", "how to spell", "how do i type this word") ||
                name && has("查", "拼写", "怎么打", "how to type", "spelling") -> GuideTask.LOOKUP
            shortcut && has("不显示", "没显示", "没有显示", "没出", "不出", "找不到", "搜不到", "没用", "失效", "没反应",
                "消失", "没生效", "不见", "没找到", "无法使用", "打不出来", "不能用了", "不管用",
                "missing", "disappeared", "disappear", "disappears", "gone", "lost", "vanished", "not appearing",
                "not working", "didn t work", "stopped working", "doesn t work", "does not work", "not showing", "doesn t show", "can t find", "cannot find", "not visible", "went away") -> GuideTask.MISSING
            (shortcut || reply) && (priority || has("双拼", "小鹤", "空格", "flypy", "double pinyin", "space bar", "space")) -> GuideTask.PRIORITY
            (reply || shortcut) && has("批量", "几句", "一次性", "多句", "多条", "一起加", "导入", "一批", "好几条", "文件添加",
                "many", "several", "multiple", "bulk", "at once", "import") -> GuideTask.IMPORT
            (reply || shortcut) && has("修改", "改掉", "改一", "编辑", "想改", "怎么改", "换掉", "删除", "删掉", "移除",
                "edit", "remove", "change", "rename", "delete", "update") -> GuideTask.EDIT
            has("加词", "加一个词", "添加词", "增加词", "add a word", "save a word") ||
                name && has("记住", "加", "保存", "存个", "存下", "打不出", "输不出", "add", "save", "remember", "teach") -> GuideTask.NAME
            has("路名", "街道", "街巷", "地址", "street", "streets", "road", "roads") &&
                (priority || has("找不到", "没有联想", "没提示", "提示", "suggestions", "suggest", "missing")) -> GuideTask.STREET
            has("品牌", "牌子", "brand", "brands") && (priority || has("选错", "补全", "空格", "wrong", "space", "suggestions")) -> GuideTask.BRAND
            (reply || shortcut) && has("自定义", "保存", "每天", "怎么存", "一句", "打整", "设", "写一", "想加",
                "快捷短语", "custom", "create", "add", "save", "reuse", "write", "set up") -> GuideTask.WRITE
            has("常用词", "常用的", "学过的词", "词频", "字词", "单词", "名字", "word", "words", "frequent", "learned") &&
                priority -> GuideTask.RANK
            has("英文", "英语", "english") && has("补全", "自动完成", "提示", "联想", "补齐", "autocomplete", "auto complete",
                "complete", "completion", "suggestions", "suggest", "predict") -> GuideTask.ENGLISH
            has("单手", "左手", "右手", "够不到", "单边", "one hand", "one handed", "left handed", "right handed", "reach the keys") -> GuideTask.HAND
            has("按键音", "按键声", "打字声", "静音", "振动", "震动", "朗读", "键盘音", "key sound", "keyboard sounds",
                "keyboard sound", "key clicks", "silent keyboard", "vibration", "vibrate", "quiet keyboard", "mute keyboard") ||
                has("打字", "键盘") && has("声音", "安静", "太响", "无声", "太吵") -> GuideTask.QUIET
            has("数字键", "数字和符号", "标点", "逗号", "顿号", "符号", "数字在哪", "number keys", "number pad", "numpad", "numbers", "symbols", "punctuation") -> GuideTask.PUNCT
            has("字号", "字太小", "字太大", "字有点小", "字好小", "字看不清", "字体", "字变大", "放大字",
                "font size", "bigger text", "larger text", "text size", "text too small") ||
                has("选字", "候选", "字词", "suggestions", "suggested words", "candidates", "letters") &&
                has("太小", "太大", "放大", "调大", "变大", "看不清", "bigger", "larger", "small", "smaller", "read") -> GuideTask.FONT
            has("暗黑", "黑暗模式", "夜间", "深色", "浅色", "黑色键盘", "键盘变黑", "晚上变黑", "暗色",
                "dark keyboard", "dark mode", "light mode", "dark theme", "night mode") -> GuideTask.DARK
            has("界面语言", "菜单语言", "语言设置", "app language", "menu language", "language of the app") ||
                has("界面", "菜单", "设置", "menu", "menus", "app") &&
                has("英文", "中文", "英语", "语言", "english", "chinese", "language") -> GuideTask.LANG
            has("拼音", "pinyin") && has("隐藏", "显示", "看不到", "不想看", "关掉", "去掉", "关闭",
                "头上", "上方", "hide", "remove", "turn off", "show", "visible", "above", "disable") -> GuideTask.PINYIN
            !talk && !shortcut && !reply &&
                has("剪贴板", "粘贴板", "编辑按钮", "编辑键", "表情按钮", "表情键", "工具栏按钮",
                    "clipboard", "edit button", "emoji button", "toolbar buttons") &&
                has("找不到", "没有了", "去哪", "在哪", "不见", "没了", "看不到", "怎么找",
                    "where", "missing", "cannot find", "can t find", "disappeared") -> GuideTask.FULL
            has("简洁", "简约", "精简", "按钮太多", "功能太多", "太复杂", "极简", "simple mode", "simple keyboard",
                "fewer buttons", "simplify") || has("buttons", "icons", "toolbar") && has("fewer", "too many", "less", "hide") -> GuideTask.SIMPLE
            has("新手", "入门", "第一次用", "刚装", "刚下载", "刚安装", "刚开始用", "启用键盘", "打开输入法", "启用输入法", "启用陈林君输入法", "打开陈林君输入法", "选择陈林君输入法", "get started",
                "getting started", "first time", "start typing", "start using") ||
                has("keyboard", "suishen", "chen linjun input", "chen linjun keyboard") && has("enable", "set up", "setup", "activate", "turn on") -> GuideTask.START
            else -> null
        }
    }
}

/** Fixed, fictional text. This example never touches an editor or a saved phrase. */
internal object SpaceExample {
    fun choices(shortcutFirst: Boolean) = if (shortcutFirst) {
        listOf("你到了请叫我。", "你")
    } else {
        listOf("你", "你到了请叫我。")
    }
}

internal enum class EverydayMode(val replies: Boolean, val guess: Boolean) {
    OFF(false, false), BOOK(true, false), BOTH(true, true);

    companion object {
        fun from(replies: Boolean, guess: Boolean) = when {
            !replies -> OFF
            guess -> BOTH
            else -> BOOK
        }
    }
}

// Shared by the two keyboard layouts and the settings preview. Widths are dp.
/** A picker draft only. No preference writes until the dialog is confirmed. */
internal class ToolbarDraft(original: List<String>) {
    private val steps = ArrayDeque<List<String>>()
    private val future = ArrayDeque<List<String>>()
    var order = original.toList()
        private set
    private val initial = original.toList()

    fun changed() = order != initial

    fun summary(english: Boolean): String {
        val before = if (english) "Now" else "当前"
        val after = if (english) "After saving" else "保存后"
        val from = ToolbarChoices.preview(initial, english)
        return if (!changed()) "$before  $from"
            else "$before  $from\n$after  ${ToolbarChoices.preview(order, english)}"
    }

    fun useLayout(reply: Boolean) = with(ToolbarChoices) {
        change(if (reply) listOf(PHRASES, CLIP, EMOJI) else listOf(EDIT, CLIP))
    }

    fun preview(saved: List<String>, english: Boolean): String {
        val name = when {
            order == saved -> if (english) "In use" else "正在用"
            else -> if (english) "Preview · unsaved" else "预览 · 未保存"
        }
        return name + "\n" + ToolbarChoices.preview(order, english)
    }

    fun canUndo() = steps.isNotEmpty()
    fun change(value: List<String>) {
        if (value == order) return
        ToolbarChoices.encode(value)
        if (steps.size == 32) steps.removeFirst()
        steps.addLast(order)
        future.clear()
        order = value.toList()
    }
    fun undo() {
        if (!canUndo()) return
        future.addLast(order)
        order = steps.removeLast()
    }
    fun canRedo() = future.isNotEmpty()
    fun redo() {
        if (!canRedo()) return
        steps.addLast(order)
        order = future.removeLast()
    }
    fun rows(): List<String> = order + ToolbarChoices.options.drop(1).filterNot { it in order }
    fun shift(id: String, by: Int) {
        if (by != 1 && by != -1) return
        val from = order.indexOf(id)
        if (from < 0 || from + by !in order.indices) return
        val next = order.toMutableList()
        next.removeAt(from)
        next.add(from + by, id)
        change(next)
    }
    fun line(id: String, english: Boolean): String {
        val rank = order.indexOf(id)
        val title = ToolbarChoices.title(id, english)
        return if (rank < 0) title else "${rank + 1} · $title"
    }
}

// Remember one explicit edit per mode, scoped to this settings screen.
internal class ToolbarRevert {
    private data class Edit(val before: List<String>, val after: List<String>)
    private val edits = mutableMapOf<Boolean, Edit>()

    fun remember(full: Boolean, before: List<String>, after: List<String>) {
        if (before == after) return
        for (list in listOf(before, after)) {
            require(full || list.size <= 1)
            ToolbarChoices.encode(list)
        }
        edits[full] = Edit(before.toList(), after.toList())
    }

    fun available(full: Boolean, current: List<String>): Boolean {
        if (edits[full]?.after != current) edits.remove(full)
        return full in edits
    }

    fun take(full: Boolean, current: List<String>) =
        if (available(full, current)) edits.remove(full)?.before else null
}

internal object ToolbarChoices {
    const val DEFAULT = ""
    const val PHRASES = "suishen_pinned_phrases"
    const val CLIP = "clipboard_window"
    const val EDIT = "unified_edit"
    const val EMOJI = "liquid_keyboard_emoji"
    val standard = listOf(CLIP, EDIT, EMOJI)
    val options = listOf(DEFAULT, PHRASES) + standard

    fun key(full: Boolean) = if (full) "full_toolbar_pin" else "simple_toolbar_pin"
    fun sanitize(value: String?) = value?.takeIf { it in options } ?: DEFAULT
    fun title(action: String, english: Boolean) = when (action) {
        PHRASES -> if (english) "Phrases" else "常用语"
        CLIP -> if (english) "Clipboard" else "剪贴板"
        EDIT -> if (english) "Edit" else "编辑"
        EMOJI -> if (english) "Emoji" else "表情"
        else -> if (english) "Default" else "默认"
    }

    fun useHint(id: String?, english: Boolean): String = when (sanitize(id)) {
        PHRASES -> if (english) "Insert a saved reply" else "插入存好的回复"
        CLIP -> if (english) "Paste copied text" else "粘贴复制的内容"
        EDIT -> if (english) "Move the cursor or select text" else "移动光标、选文字"
        EMOJI -> if (english) "Pick an emoji" else "选一个表情"
        else -> if (english) "Find buttons in Tools" else "需要时点「工具」"
    }

    fun pickLabel(id: String, selected: Boolean, english: Boolean): String {
        val mark = if (selected) "  ✓" else ""
        return simpleTitle(id, english) + mark + "\n" + useHint(id, english)
    }

    // A choice made on a stale settings screen must never replace a newer one.
    fun canApply(full: Boolean, openFull: Boolean, original: List<String>, live: List<String>) =
        full == openFull && original == live

    fun simpleTitle(id: String?, english: Boolean): String {
        val selected = sanitize(id)
        return if (selected != DEFAULT) title(selected, english)
        else if (english) "Leave empty (default)" else "中间留空（默认）"
    }

    fun tools(full: Boolean, selected: String?): List<String> {
        val pin = sanitize(selected)
        val rest = if (full) standard else emptyList()
        return if (pin.isEmpty()) rest else listOf(pin) + rest.filterNot { it == pin }
    }

    // A missing or stale list keeps the older pinned order. An intentionally
    // clear toolbar has a distinct representation. Never persist translated text.
    const val FULL_ORDER = "full_toolbar_order"
    private const val PREFIX = "v1/"
    fun restore(saved: String?, previous: String?): List<String> {
        if (saved == PREFIX) return emptyList()
        if (saved?.startsWith(PREFIX) == true) {
            val list = saved.removePrefix(PREFIX).split(',')
            if (list.distinct() == list && list.all { it in options && it != DEFAULT }) return list
        }
        return tools(true, previous)
    }

    fun encode(order: List<String>): String {
        require(order.distinct() == order && order.all { it in options && it != DEFAULT })
        return PREFIX + order.joinToString(",")
    }

    fun select(order: List<String>, id: String, show: Boolean): List<String> = when {
        id == DEFAULT || id !in options -> order
        !show -> order - id
        id in order -> order
        else -> order + id
    }

    fun first(order: List<String>, id: String) =
        if (id in order) listOf(id) + (order - id) else order

    fun preview(order: List<String>, english: Boolean): String {
        if (order.isEmpty()) return if (english) "No middle buttons" else "中间留空"
        return order.joinToString("  →  ") { title(it, english) }
    }

    // Retain a stable leading group as the window narrows. Never shrink an
    // action below its touch target just to fit one more. All remain in Tools.
    fun width(action: String, english: Boolean) = when (action) {
        CLIP -> if (english) 80 else 64
        PHRASES -> if (english) 72 else 64
        EMOJI -> if (english) 56 else 52
        else -> 52
    }

    fun visible(full: Boolean, pin: String?, space: Int, english: Boolean): List<String> =
        visible(tools(full, pin), space, english)

    // Same width policy as ButtonsBarUi. This is a preview for the
    // packaged keyboard, not a measurement of another app's IME window.
    data class Placement(val shown: List<String>, val rest: List<String>, val promote: String?) {
        fun description(english: Boolean): String {
            val slots = mutableListOf(if (english) "Tools" else "工具")
            slots += shown.map { title(it, english) }
            slots += if (english) "Microphone" else "麦克风"
            slots += if (english) "Hide keyboard" else "收起键盘"
            val caption = (if (english) "Keyboard preview, " else "键盘预览，") +
                slots.joinToString(if (english) ", " else "、")
            return if (rest.isEmpty()) caption else caption + (if (english) ". " else "。") + note(english)
        }

        fun note(english: Boolean): String {
            if (rest.isEmpty()) return ""
            val more = ToolbarChoices.preview(rest, english)
            return if (english) "Likely in Tools at this width · $more" else "按当前宽度，可能要点「工具」才能找到 $more"
        }
    }

    fun placement(order: List<String>, screenDp: Int, english: Boolean): Placement {
        // Tools 58, microphone 48, Hide 34 + 12 (theme candidate and comment heights).
        val space = screenDp.coerceAtLeast(0) - (58 + 48 + 34 + 12)
        val visible = visible(order, space, english)
        val rest = order.drop(visible.size)
        val move = rest.firstOrNull { width(it, english) <= space && it != order.firstOrNull() }
        return Placement(visible, rest, move)
    }

    fun visible(order: List<String>, space: Int, english: Boolean): List<String> {
        var left = space.coerceAtLeast(0)
        return order.takeWhile {
            val need = width(it, english)
            if (left < need) false else {
                left -= need
                true
            }
        }
    }
}
