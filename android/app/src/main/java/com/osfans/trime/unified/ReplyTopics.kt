// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import java.util.Locale

/** This is the picker library. Only an explicit Save puts a reply into the user's local list. */
internal object ReplyTopics {
    data class Topic(val zh: String, val en: String, val rows: List<ReplyShelf.Example>)

    private val quick = Topic("常用回复", "Everyday replies", ReplyShelf.all)
    private val meet = Topic("见面接人", "Meeting up", listOf(
            ReplyShelf.Example("我在路口等你，过马路别着急。", "wzlk", false),
            ReplyShelf.Example("我穿了一件蓝色外套。", "wclj", false),
            ReplyShelf.Example("你先找个地方坐，我到了来找你。", "nxzg", false),
            ReplyShelf.Example("我们在二号出口碰头吧。", "ehck", false),
            ReplyShelf.Example("车已经到了，我先上车。", "cyjd", false),
            ReplyShelf.Example("这边不方便停车，我往前走一点。", "bftc", false),
            ReplyShelf.Example("我在便利店旁边。", "blfp", false),
            ReplyShelf.Example("要不要我顺路来接你？", "sljn", false),
            ReplyShelf.Example("I’ll wait at the corner. Take your time crossing.", "corner", true),
            ReplyShelf.Example("I’m wearing a blue jacket.", "jacket", true),
            ReplyShelf.Example("Grab a seat. I’ll find you when I get there.", "grabseat", true),
            ReplyShelf.Example("Let’s meet at Exit 2.", "exitb", true),
            ReplyShelf.Example("My ride is here. I’m getting in.", "ride", true),
            ReplyShelf.Example("There’s nowhere to park here. I’ll walk a bit farther.", "park", true),
            ReplyShelf.Example("I’m next to the convenience store.", "store", true),
            ReplyShelf.Example("Would you like me to pick you up on the way?", "pickup", true),
        ))
    private val home = Topic("家里日常", "At home", listOf(
            ReplyShelf.Example("晚上想吃什么？", "wsxc", false),
            ReplyShelf.Example("我顺路买菜回来。", "slmc", false),
            ReplyShelf.Example("我今天晚点回家，你们先吃。", "wdhj", false),
            ReplyShelf.Example("家里还缺什么？", "jlhq", false),
            ReplyShelf.Example("出门记得带伞。", "jdds", false),
            ReplyShelf.Example("我去接孩子，你直接回家吧。", "jqhz", false),
            ReplyShelf.Example("东西我放在餐桌上了。", "czsl", false),
            ReplyShelf.Example("等我忙完给你打个视频。", "mwsp", false),
            ReplyShelf.Example("What would you like for dinner?", "dinner", true),
            ReplyShelf.Example("I’ll get groceries on the way home.", "groceries", true),
            ReplyShelf.Example("I’ll be home late. Go ahead and eat without me.", "eatfirst", true),
            ReplyShelf.Example("What else do we need at home?", "needhome", true),
            ReplyShelf.Example("Remember to take an umbrella.", "umbrella", true),
            ReplyShelf.Example("I’ll pick up the kids. You can go straight home.", "kids", true),
            ReplyShelf.Example("I left it on the dining table.", "table", true),
            ReplyShelf.Example("I’ll video call you when I’m done.", "video", true),
        ))
    private val work = Topic("工作沟通", "At work", listOf(
            ReplyShelf.Example("我先发个草稿，大家看看方向对不对。", "xfcg", false),
            ReplyShelf.Example("我把需要你看的地方标黄了。", "bhlw", false),
            ReplyShelf.Example("我看到了，今天下班前给你答复。", "xbqdf", false),
            ReplyShelf.Example("能把文件也发到群里吗？", "fdql", false),
            ReplyShelf.Example("请用这次发的附件，上一份有误。", "zcfj", false),
            ReplyShelf.Example("我晚点补上图片。", "bstp", false),
            ReplyShelf.Example("还有一个地方想和你确认。", "hyqr", false),
            ReplyShelf.Example("我这边准备好了，随时可以开始。", "zbhl", false),
            ReplyShelf.Example("I’ll share a draft so we can check that we’re on the right track.", "draft", true),
            ReplyShelf.Example("I highlighted the parts I’d like you to review.", "mark", true),
            ReplyShelf.Example("Got it. I’ll get back to you by the end of the day.", "beforeend", true),
            ReplyShelf.Example("Could you share the file in the group chat too?", "groupfile", true),
            ReplyShelf.Example("Please use this attachment. There was an error in the last one.", "latest", true),
            ReplyShelf.Example("I’ll add the images later.", "images", true),
            ReplyShelf.Example("There’s one more thing I’d like to check with you.", "checkone", true),
            ReplyShelf.Example("I’m ready whenever you are.", "ready", true),
        ))
    private val shopping = Topic("购物退换", "Shopping", listOf(
            ReplyShelf.Example("请问这个尺码还能补货吗？", "cmbh", false),
            ReplyShelf.Example("可以帮我量一下长度吗？", "lycd", false),
            ReplyShelf.Example("我想换个大一号的。", "dyh", false),
            ReplyShelf.Example("可以分开包装吗？", "fkbz", false),
            ReplyShelf.Example("我想开电子发票。", "dzfp", false),
            ReplyShelf.Example("请问运费怎么算？", "yfzm", false),
            ReplyShelf.Example("麻烦发一下退货流程。", "thlc", false),
            ReplyShelf.Example("我先看看，选好了告诉你。", "xxkk", false),
            ReplyShelf.Example("Will you be restocking this size?", "restock", true),
            ReplyShelf.Example("Could you measure the length for me?", "measure", true),
            ReplyShelf.Example("I’d like to exchange this for the next size up.", "larger", true),
            ReplyShelf.Example("Could you pack these separately?", "separate", true),
            ReplyShelf.Example("I’d like a digital invoice.", "receipt", true),
            ReplyShelf.Example("How much is shipping?", "shipping", true),
            ReplyShelf.Example("Could you tell me how to return this?", "return", true),
            ReplyShelf.Example("I’ll take a look and let you know what I choose.", "browse", true),
        ))
    private val school = Topic("上课学习", "Studying", listOf(
            ReplyShelf.Example("刚才那一步能再讲一遍吗？", "zjyb", false),
            ReplyShelf.Example("这道题还有其他解法吗？", "qtjf", false),
            ReplyShelf.Example("我先自己试一次。", "wzjs", false),
            ReplyShelf.Example("能举个简单的例子吗？", "jdlz", false),
            ReplyShelf.Example("我们一起对一下答案吧。", "dyda", false),
            ReplyShelf.Example("笔记整理好后我发给你。", "bjzl", false),
            ReplyShelf.Example("下次上课需要带什么？", "xcsk", false),
            ReplyShelf.Example("请问作业什么时候交？", "zysh", false),
            ReplyShelf.Example("Could you go over that last step again?", "repeat", true),
            ReplyShelf.Example("Is there another way to solve this problem?", "method", true),
            ReplyShelf.Example("Let me try it on my own first.", "myself", true),
            ReplyShelf.Example("Could you give a simple example?", "example", true),
            ReplyShelf.Example("Let’s compare our answers.", "answers", true),
            ReplyShelf.Example("I’ll send you my notes once I’ve organized them.", "notes", true),
            ReplyShelf.Example("What should I bring to the next class?", "bring", true),
            ReplyShelf.Example("When is the assignment due?", "due", true),
        ))
    private val busy = Topic("不方便回复", "Busy right now", listOf(
            ReplyShelf.Example("周围有点吵，我找个安静的地方。", "zwyc", false),
            ReplyShelf.Example("我这边不方便听语音，麻烦发文字。", "fwzj", false),
            ReplyShelf.Example("我正在赶车，坐下来再仔细看。", "zggc", false),
            ReplyShelf.Example("手机快没电了，充上电再联系。", "sjmd", false),
            ReplyShelf.Example("你先把问题发过来，我有空就看。", "xfw", false),
            ReplyShelf.Example("这会儿信号不太稳定，我们改用文字吧。", "xhbtw", false),
            ReplyShelf.Example("我今天可能没法及时回消息。", "jtmf", false),
            ReplyShelf.Example("急事请直接打电话。", "jsdh", false),
            ReplyShelf.Example("It’s noisy here. I’ll find somewhere quiet.", "noisy", true),
            ReplyShelf.Example("I can’t listen to voice messages right now. Could you text me?", "textonly", true),
            ReplyShelf.Example("I’m rushing to catch my train. I’ll read it once I’m seated.", "busride", true),
            ReplyShelf.Example("My battery is low. I’ll get back to you once I can charge my phone.", "battery", true),
            ReplyShelf.Example("Send me the question. I’ll take a look when I can.", "question", true),
            ReplyShelf.Example("The connection is patchy. Let’s switch to text.", "signal", true),
            ReplyShelf.Example("I may be slow to reply today.", "delayed", true),
            ReplyShelf.Example("If it’s urgent, please call me.", "urgent", true),
        ))
    private val short = Topic("简单几句", "Quick answers", listOf(
            ReplyShelf.Example("等我一下", "dwyx", false),
            ReplyShelf.Example("辛苦你了", "xknl", false),
            ReplyShelf.Example("今天晚上", "jtws", false),
            ReplyShelf.Example("好的好的", "hdhd", false),
            ReplyShelf.Example("非常感谢", "fcgx", false),
            ReplyShelf.Example("不用客气", "bykq", false),
            ReplyShelf.Example("不好意思", "bhys", false),
            ReplyShelf.Example("下次再聊", "xczl", false),
            ReplyShelf.Example("Hang on a second.", "hoas", true),
            ReplyShelf.Example("Thanks for all your hard work.", "hardwork", true),
            ReplyShelf.Example("Tonight works for me.", "tonight", true),
            ReplyShelf.Example("Sure thing!", "sure", true),
            ReplyShelf.Example("Thanks so much!", "tsm", true),
            ReplyShelf.Example("You're welcome!", "yw", true),
            ReplyShelf.Example("Sorry about that.", "sat", true),
            ReplyShelf.Example("Let's catch up later.", "later", true),
        ))
    private val travel = Topic("出行问路", "Getting around", listOf(
            ReplyShelf.Example("请问这趟车到火车站吗？", "dhcz", false),
            ReplyShelf.Example("还有几站到市中心？", "jzsd", false),
            ReplyShelf.Example("我在路口东北角。", "dbj", false),
            ReplyShelf.Example("你下车后往右走。", "xyw", false),
            ReplyShelf.Example("我把导航路线发给你。", "dhlx", false),
            ReplyShelf.Example("请问从哪个出口走最近？", "ngck", false),
            ReplyShelf.Example("这条路正在施工，得绕一下。", "zlsg", false),
            ReplyShelf.Example("到了小区门口给我发条消息。", "xqmk", false),
            ReplyShelf.Example("Does this bus go to the train station?", "train", true),
            ReplyShelf.Example("How many stops to the city center?", "stops", true),
            ReplyShelf.Example("I'm at the northeast corner of the intersection.", "cornerne", true),
            ReplyShelf.Example("Turn right when you get off.", "right", true),
            ReplyShelf.Example("I'll send you the directions.", "route", true),
            ReplyShelf.Example("Which exit is closest?", "exit", true),
            ReplyShelf.Example("This street is under construction. We'll need a detour.", "detour", true),
            ReplyShelf.Example("Text me when you get to the gate.", "gate", true),
        ))
    private val file = Topic("传文件", "Sharing files", listOf(
            ReplyShelf.Example("我把文件放到 Google Drive 了。", "gdwj", false),
            ReplyShelf.Example("请用浏览器打开这个链接。", "llqdk", false),
            ReplyShelf.Example("我发的是 Excel 工作表。", "excelb", false),
            ReplyShelf.Example("能把表格导出成 PDF 吗？", "dzpdf", false),
            ReplyShelf.Example("文件有点大，还在上传。", "zsc", false),
            ReplyShelf.Example("这次只改了文件名。", "gwjm", false),
            ReplyShelf.Example("我把照片和视频分开传。", "fkc", false),
            ReplyShelf.Example("链接过期了，我重新发。", "ljgq", false),
            ReplyShelf.Example("I put the file in Google Drive.", "drive", true),
            ReplyShelf.Example("Please open this link in a browser.", "browser", true),
            ReplyShelf.Example("I sent an Excel worksheet.", "sheet", true),
            ReplyShelf.Example("Could you export the spreadsheet as a PDF?", "pdf", true),
            ReplyShelf.Example("The file is large. It's still uploading.", "upload", true),
            ReplyShelf.Example("I only renamed the file this time.", "rename", true),
            ReplyShelf.Example("I'll upload the photos and videos separately.", "photos", true),
            ReplyShelf.Example("The link expired. I'll send a new one.", "link", true),
        ))
    private val problem = Topic("遇到问题", "Something went wrong", listOf(
            ReplyShelf.Example("我刚才又试了一次，还是不行。", "hsbx", false),
            ReplyShelf.Example("你用的是哪个版本？", "ngbb", false),
            ReplyShelf.Example("能把出错时的提示发给我吗？", "ccts", false),
            ReplyShelf.Example("我先备份一下再更新。", "bfgx", false),
            ReplyShelf.Example("我切到 Wi-Fi 再试一次。", "hww", false),
            ReplyShelf.Example("现在可以正常打开了。", "zcdk", false),
            ReplyShelf.Example("我把操作步骤写下来。", "czbz", false),
            ReplyShelf.Example("我在另一台手机上也试试。", "lysj", false),
            ReplyShelf.Example("I just tried again. It still doesn't work.", "retry", true),
            ReplyShelf.Example("Which version are you using?", "version", true),
            ReplyShelf.Example("Could you send me the error message?", "error", true),
            ReplyShelf.Example("I'll make a backup before updating.", "backup", true),
            ReplyShelf.Example("I'll switch to Wi-Fi and try again.", "wifi", true),
            ReplyShelf.Example("It opens normally now.", "opens", true),
            ReplyShelf.Example("I'll write down the steps.", "steps", true),
            ReplyShelf.Example("I'll try it on another phone too.", "phone", true),
        ))
    private val chat = Topic("接着聊", "Keep chatting", listOf(
            ReplyShelf.Example("什么意思", "smys", false),
            ReplyShelf.Example("一路顺风", "ylsf", false),
            ReplyShelf.Example("还是这样吗？", "hszym", false),
            ReplyShelf.Example("你还有几站", "nhyjz", false),
            ReplyShelf.Example("明天见，早点休息。", "mtj", false),
            ReplyShelf.Example("有空再联系。", "ykzl", false),
            ReplyShelf.Example("你先说，我听着。", "nxs", false),
            ReplyShelf.Example("等我两分钟。", "dwlfz", false),
            ReplyShelf.Example("What do you mean?", "mean", true),
            ReplyShelf.Example("Have a safe trip!", "safetrip", true),
            ReplyShelf.Example("Is it still the same?", "still", true),
            ReplyShelf.Example("How many stops do you have left?", "morestops", true),
            ReplyShelf.Example("See you tomorrow. Get some rest.", "restup", true),
            ReplyShelf.Example("Let’s talk when you’re free.", "whenever", true),
            ReplyShelf.Example("Go ahead, I’m listening.", "listening", true),
            ReplyShelf.Example("Give me two minutes.", "twomins", true),
        ))
    val topics = listOf(quick, short, chat, busy, meet, travel, home, work, file, school, shopping, problem)
    // Keep the export order independent of the display language and the menu.
    private val paired = listOf(meet, home, work, shopping, school, busy, short, travel, file, problem).flatMap { it.rows }
    val catalog = quick.rows + paired.filterNot { it.english } + paired.filter { it.english } + chat.rows
    private val spaces = Regex("\\s+")
    private fun clean(text: String) = text.trim().lowercase(Locale.ROOT).replace('’', '\'')
        .replace('‑', '-').replace('–', '-').replace('　', ' ').replace(spaces, " ")
    private val searchable = catalog.associateWith { clean(it.text) }
    private val names = topics.flatMap { topic ->
        topic.rows.map { it to clean(topic.zh + " " + topic.en) }
    }.toMap()

    // Look through BOTH tabs. Keep exact letters and full messages ahead of partial matches.
    // Match the actual shortcut after collision resolution. Saved entries don't suggest a new code.
    fun search(query: String, english: Boolean, state: ReplyShelf.Options): List<ReplyShelf.Example> {
        val key = clean(query)
        if (key.isEmpty()) return emptyList()
        val terms = key.split(' ')
        return catalog.mapNotNull { item ->
            val name = names.getValue(item)
            val phrase = searchable.getValue(item)
            val code = state.letters(item)
            val priority = when {
                phrase == key || code == key -> 0
                phrase.startsWith(key) -> 1
                code.startsWith(key) -> 2
                key in phrase -> 3
                terms.all { it in phrase || it in name || it in code } -> 4
                else -> return@mapNotNull null
            }
            item to (priority * 2 + if (item.english == english) 0 else 1)
        }.sortedBy { it.second }.map { it.first }
    }

    // Preserve the order that will actually be saved, including picks hidden behind another tab.
    fun show(topic: Int, english: Boolean, query: String, state: ReplyShelf.Options,
             selected: Set<ReplyShelf.Example>, reviewing: Boolean): List<ReplyShelf.Example> = when {
        reviewing -> catalog.filter { it in selected }
        query.isNotBlank() -> search(query, english, state)
        else -> topics[topic].rows.filter { it.english == english }
    }

    fun reviewFirst(selected: Set<ReplyShelf.Example>, shown: List<ReplyShelf.Example>, reviewing: Boolean) =
        !reviewing && (selected.size > 1 || !shown.containsAll(selected))

    fun writeYourOwn(raw: String, picks: Set<ReplyShelf.Example>, blocked: Boolean): String? =
        if (picks.isNotEmpty()) null else PhraseTools.missingWord(raw, blocked)
}
