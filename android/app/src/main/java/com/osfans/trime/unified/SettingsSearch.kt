// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import java.text.Normalizer
import java.util.Locale

/** Only a tap can run an action. Keys are independent of the displayed language. */
internal data class Setting(
    val title: String,
    val group: String,
    val keywords: String = "",
    val help: HelpTopic? = null,
    val shortcut: String? = null,
    val open: () -> Unit,
) {
    val key get() = shortcut ?: help?.name
}

internal object SettingsSearch {
    private val separators = Regex("[\\s\\p{Z}\\p{P}]+")
    private val prefix = Regex("^(?:请问|我想要|我想|怎么才能|怎么|如何|怎样|帮我|让|打开|关闭|关掉|去掉|隐藏|显示|找到|把|how do i |how can i |how to |turn (?:off|on) |where is |show me )+")
    private val ending = Regex("(?:怎么办|怎么弄|怎么关掉|怎么关|怎么开|在哪里|在哪|关掉|去掉|吗|呢|呀|啊|了)+$")
    private val failure = Regex("(?:为什么|为啥|又|从|还是|一直|手机|电脑)?(?:没同步|同步失败|同步没成功|没有同步|同步不了)(?:怎么办|了|呢|啊)?")
    private val byName = buildMap {
        fun link(id: String, names: String) {
            for (label in names.split('|')) put(label, id)
        }
        for (area in SyncPanels.Area.entries) {
            link(area.name, area.zh.lowercase(Locale.ROOT).replace(" ", "") + "|" + area.en.lowercase(Locale.ROOT))
        }
        link("DRIVE", "google drive|drive|谷歌云盘|谷歌硬盘|云盘|云同步|云端硬盘|云盘同步|不用数据线|无线同步|自动同步|不插线|断开同步|连接云盘|定时同步|换手机同步|和电脑同步|手机和电脑同步|自动上传|google drive sync|drive sync|sync with pc|sync with computer|without cable|sync without cable|without usb|sync without usb|connect drive|disconnect drive|wireless sync|automatic sync|cloud sync")
        link("USB", "usb|usb同步|同步文件夹|使用usb|没网|离线同步|电脑连线|数据线|交换目录|文件传输|没有谷歌账号|选文件夹|不用谷歌|不用云盘|插线同步|用数据线同步|cable sync|usb folder|sync by cable|usb transfer|offline sync|no google account|without drive")
        link("HISTORY", "历史记录|同步失败|同步记录|最近7天|交换记录|上次同步|同步成功|查看同步记录|最近学的词|最近学了什么|上次是什么时候同步的|sync history|sync failed|last synced|did it sync|when did it sync|failed sync|last sync|recent words|why did sync fail")
        link("BACKUP", "备份|备份文件|备份全部|整机备份|恢复备份|还原|导出备份|导入备份|从文件恢复|恢复|换机|换手机|换新手机|新手机|迁移数据|换手机全部迁移|换手机怎么转移|把数据搬到新手机|zip|new phone|switch phones|change phones|new device|move to a new phone|backup file|backup|back up|restore|restore from zip|restore backup")
        link("MERGE", "冲突|合并词频|词频合并|同步规则|时间优先|按时间|以时间为准|按快照时间|选词次数|合并规则|同步冲突|哪个为准|两边不一样|保留最新|按时间合并|以最新为准|冲突处理|merge rule|merge rules|merge|sync conflict|conflict|newest first|prefer newer|keep newest|keep the newest")
        link("DICTIONARY", "词典和常用语|词典与短语|词典和短语|dictionary & phrases|dictionary and shortcuts")
        link("BOOK", "个人词典|我的字典|我的词典|my dictionary|personal dictionary")
        link("ADD", "加词|加一个词|添加新词|添加一个词|add a name|add word|add a word")
        link("PHRASE", "自定义短语|我的常用语|存常用语|my phrases|custom phrases")
        link("ENGLISH", "英文下一句|句号后提示|句末提示|下一句提示|英文下一词|英文句号|英文逗号|逗号后也提示|英文接着写|english suggestions|next sentence|next word in english|after a comma|after a period|sentence starters")
        link("DRIVE", "tb|tongbu|zdtb|自动同步词频|同步词频|词频同步|手机电脑同步|跟电脑同步|和电脑一起用|谷歌云同步|google云盘|google硬盘|googledrive|gdrive|sync to pc|pc sync|auto sync|google cloud sync")
        link("USB", "插线|有线同步|没谷歌账号|不用谷歌账号|usb sync|usb cable|wired sync|sync via usb")
        link("HISTORY", "tbjl|同步状态|同步日志|没同步上|没有同步成功|同步报错|同步时间|有没有同步|上次同步时间|同步到哪了|sync log|sync errors|sync status|sync not working")
        link("BACKUP", "bf|hsj|beifen|huanji|huanshouji|换个手机|手机搬家|换手机搬家|换手机怎么迁移|搬到新手机|迁移到新手机|换手机怎么备份|备份与恢复|move to new phone|transfer to new phone|phone migration")
        link("MERGE", "按时间同步|按时间优先|以新的为准|以哪个为准|keep latest")
        link("PHRASE", "cyy|zdydy|changyongyu|个人短语|专属短语|我的短语|快捷短语|saved phrases")
        link("BOOK", "cidian|我的词库|自定义词库|个人词库|personal words")
        link("PINYIN", "pyl|pinyinlan|打字上面那行|打字上面那一行|打字时上面那行|键盘上面那行拼音|上面那行拼音|上面那一行拼音|键盘上面的拼音|键盘上方的拼音|候选字上面的拼音|拼音那一行|拼音行|拼音条|拼音栏|pinyin line|pinyin bar|preedit|pre edit")
        link("SHORT", "cakg|长按说话|长按空格说话|按住空格说话|按住说话|按住说一句|松手结束|空格说话|空格键说话|长按空格键|空格键语音|短语音|短句听写|语音快捷键|ptt|hold space|hold spacebar|hold to talk|push to talk|short dictation")
        link("LONG", "tx|cdtx|tingxie|听写|口述|长语音|长段输入|长段语音|说一大段|一直听|一直录|不要自动暂停|不限时听写|持续录音|dictation|continuous dictation|keep recording")
        link("RECOGNITION", "yy|yysr|yuyin|语音|语音输入|麦克风|收音|听不清|中英混说|中英文混说|语音识别|语音语言|兼容收音|mic|microphone|speech|voice|voice input|speech recognition|speech to text|asr")
        link("CONFIRM", "确认|确认插入|听写确认|语音确认|先确认再插入|直接上屏|说完直接出字|插入前编辑|review|review dictation|confirm before inserting")
        link("NOISE", "没有听清|没听清|没检测到人声|没有检测到人声|没检测到人身|噪音|杂音|no speech|background noise")
        link("PACKS", "mx|zq|zqb|lxzqb|moxing|zengqiang|模型|本地模型|离线模型|小模型|语音模型|听写模型|下载模型|安装模型|导入模型|增强|增强包|下载增强包|安装增强包|离线增强|语音增强|中英混说增强|ai模型|model|models|local model|offline model|voice model|speech model|pack|packs|offline packs|add ons|enhancements")
        link("LOOKUP_BRANDS", "pp|pinpai|品牌|找品牌|搜品牌|牌子|英文品牌|中文品牌|品牌怎么打|地名|世界地名|机场|机场代码|三字码|brand|brands|find brands|airport|airport code|place names")
        link("INITIALS", "jp|szm|jianpin|简拼|首字母|拼音首字母|只打首字母|pinyin initials|initials")
        link("CLIP", "jtb|jiantieban|剪切板|剪贴板|粘贴板|复制历史|粘贴记录|clipboard|paste history")
        link("DISPLAY", "ahms|暗黑|深色|夜间|跟随系统|dark|night|theme")
        link("LANG", "界面语言|设置语言|language|app language")
        link("FEEDBACK", "按键音|按键声|振动|震动|haptics")
    }

    // Some rows have no stable key. Match their two actual labels only, never
    // arbitrary keywords, and leave a missing row out of the results.
    private val labels = mapOf(
        "PACKS" to setOf("离线增强包", "Offline packs"),
        "RECOGNITION" to setOf("识别语言", "Speech language"),
        "LOOKUP_BRANDS" to setOf("找品牌、地名和机场", "Find brands, places and airports"),
        "INITIALS" to setOf("用首字母找词", "Find words by initials"),
        "CONFIRM" to setOf("直接写入与确认", "Direct insertion and confirmation"),
        "NOISE" to setOf("检查短句中的杂音", "Check short clips for noise"),
    )

    private fun row(index: List<Setting>, key: String?): Setting? {
        if (key == null) return null
        index.firstOrNull { it.key == key }?.let { return it }
        val titles = labels[key] ?: return null
        return index.firstOrNull { it.title in titles && it.shortcut == null }
    }

    private fun ordered(text: String) = text.split(' ').sorted().joinToString(" ")
    private val englishPhrases = byName.keys.filter { ' ' in it }
        .groupBy(::ordered).mapValues { (_, names) -> names.map { byName[it] }.distinct().singleOrNull() }

    private fun target(text: String): String? {
        if (text.length > 64) return null
        val compact = if (text.any { it in '一'..'鿿' }) text.replace(" ", "") else text
        val key = compact.replace(prefix, "")
        if (key in listOf("同步", "sync")) return "DRIVE"
        if (key in listOf("同步了吗", "同步了没", "同步成功了吗")) return "HISTORY"
        if (failure.matches(key)) return "HISTORY"
        if (key in listOf("不用数据线怎么同步", "不用数据线同步", "不插线同步")) return "DRIVE"
        return byName[compact] ?: byName[key] ?: byName[key.replace(ending, "")]
            ?: if (' ' in key) englishPhrases[ordered(key)] else null
    }

    // Suggest a spelling only when no setting matched. Do not approximate
    // actions like reset, short initials, names or multi-word queries.
    private val tolerant = listOf(
        "clipboard", "dictation", "microphone", "brands", "model", "models",
        "enhancements", "initials", "language", "tingxie", "pinpai", "moxing",
    )

    private fun oneEdit(a: String, b: String): Boolean {
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        val i = a.commonPrefixWith(b).length
        return when {
            a.length > b.length -> a.substring(i + 1) == b.substring(i)
            a.length < b.length -> a.substring(i) == b.substring(i + 1)
            i == a.length -> false
            a.substring(i + 1) == b.substring(i + 1) -> true
            else -> i + 1 < a.length && a[i] == b[i + 1] && a[i + 1] == b[i] &&
                a.substring(i + 2) == b.substring(i + 2)
        }
    }

    data class Matches(val items: List<Setting>, val direct: Setting?, val topic: HelpTopic?, val problem: GuideTask?)

    fun find(index: List<Setting>, query: String): Matches {
        if (query.length > 96 || query.isBlank()) return Matches(emptyList(), null, null, null)
        val text = Normalizer.normalize(query, Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT).replace(separators, " ").trim()
        if (text.isEmpty()) return Matches(emptyList(), null, null, null)
        val words = text.split(' ')
        val key = target(text)
        val direct = row(index, key)
        val topic = if (direct == null) HelpTopic.find(query) else direct.help
        val problem = if (direct == null) ProblemGuide.resolve(query) else null
        val confirmation = if (direct == null && problem == GuideTask.REVIEW) row(index, "CONFIRM") else null
        val items = index.mapNotNull { item ->
            val title = item.title.lowercase(Locale.ROOT)
            val score = when {
                item === direct -> 0
                title == text -> 1
                item === confirmation -> 2
                topic != null && topic == item.help -> 3
                title.startsWith(text) -> 4
                words.all(title::contains) -> 5
                words.all(("$title " + item.group + " " + item.keywords).lowercase(Locale.ROOT)::contains) -> 6
                else -> return@mapNotNull null
            }
            item to score
        }.sortedBy { it.second }.map { it.first }.distinctBy { it.title }.take(16)
        if (items.isEmpty() && problem == null && key == null &&
            text.length in 5..13 && text.all { it in 'a'..'z' }
        ) {
            val suggestion = tolerant.filter { oneEdit(text, it) }.mapNotNull { byName[it] }.distinct().singleOrNull()
            return Matches(listOfNotNull(row(index, suggestion)), null, null, null)
        }
        return Matches(items, direct, topic, problem)
    }
}

/** A single in-memory visit, never a saved search history. */
internal class SearchVisit<P> {
    data class Origin<P>(
        val page: P, val full: Boolean, val expanded: SyncPanels.Area?, val query: String,
        val settingsY: Int, val resultsY: Int,
        val voice: VoicePanels.Area? = null, val typing: TypingArea? = null, val trail: String = "",
        val syncY: Int = 0, val voiceY: Int = 0,
    )
    private var origin: Origin<P>? = null
    val active get() = origin != null
    fun enter(
        page: P, full: Boolean, panels: SyncPanels, query: String, settingsY: Int, resultsY: Int,
        voice: VoicePanels? = null, typing: TypingPanels? = null, syncY: Int = 0, voiceY: Int = 0,
    ) {
        origin = Origin(
            page, full, panels[full], query, settingsY.coerceAtLeast(0), resultsY.coerceAtLeast(0),
            voice?.get(full), typing?.get(full), typing?.snapshot(full).orEmpty(),
            syncY.coerceAtLeast(0), voiceY.coerceAtLeast(0),
        )
    }
    fun clear() { origin = null }
    fun back(panels: SyncPanels, voice: VoicePanels? = null, typing: TypingPanels? = null): Origin<P>? {
        val saved = origin ?: return null
        clear()
        panels.collapse(saved.full)
        saved.expanded?.let { panels.open(saved.full, it.name) }
        voice?.collapse(saved.full)
        saved.voice?.let { voice?.open(saved.full, it.name) }
        typing?.let { panel ->
            if (saved.typing != null) panel.select(saved.full, saved.typing)
            else panel[saved.full]?.let { panel.select(saved.full, it, toggle = true) }
            panel.restoreTrail(saved.full, saved.trail)
        }
        return saved
    }
}
