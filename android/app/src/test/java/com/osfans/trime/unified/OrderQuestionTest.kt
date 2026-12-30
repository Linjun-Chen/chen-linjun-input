// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class OrderQuestionTest : StringSpec({
    listOf("为什么一打 mz 第一个就是名字", "怎么 mz 首选是名字", "为什么打mz第一个显示的是名字", "为什么mz排在第一的是名字",
        "能不能发消息和写文章各用一套顺序", "发信息和记笔记的词能分别调吗", "发微信和写邮件用不同顺序", "发短信和写作能分开吗",
        "我只想聊天的时候把谢谢放前面", "发消息时先选谢谢", "发短信怎么把明天移到第一个", "能让聊天里的好的放在前面吗",
        "Different suggestions for messages and notes", "Separate texting from writing", "Can I use different words in chats and emails",
        "I want 谢谢 first in chats", "Put 好的 at the front in messages", "Can I see 明天 first when texting"
    ).forEachIndexed { i, q ->
        "Conversational question $i" { HelpTopic.find(q) shouldBe HelpTopic.CHAT }
    }
    listOf("发消息的顺序不一样", "聊天记录和写作笔记分开保存", "聊天列表第一个是谢谢", "用两套账号聊天", "我的联系人怎么排在前面",
        "能不能调整聊天窗口顺序", "写笔记和写邮件分开", "发信息给同事", "为什么我打mz第一个是我的名字",
        "怎么给mz添加一个名字", "第一个名字是谁", "为什么打mm第一个就是名字", "名字和聊天分开", "语音输入发消息和写作分开",
        "聊天时把会议放前面", "发消息我想存一句谢谢", "Chat history and notes are different", "Show the chat list first",
        "Different order of messages and emails", "Show contacts first in messages", "I prefer email to texting", "Separate writing from music"
    ).forEachIndexed { i, q ->
        "No automatic chat navigation $i" { (HelpTopic.find(q) == HelpTopic.CHAT) shouldBe false }
    }
})
