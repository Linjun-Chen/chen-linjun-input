// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class WordPreviewTest : StringSpec({
    val map = mapOf('小' to 'x', '舟' to 'z', '路' to 'l', '地' to 'd', '铁' to 't')
    val empty = WordPreview(emptyList())
    fun word(w: String, code: String = "") = empty.letters(w, code, map, true, false)

    "New names get letters without opening an extra dialog" {
        word("小舟") shouldBe "xz"
        word("小舟路") shouldBe "xzl"
        word("Google Drive") shouldBe "gd"
        word("OpenAI") shouldBe "oai"
        word("Google 地铁") shouldBe "gdt"
    }
    "Typing letters keeps the user's choice even if the word changes" {
        word("小舟", " MyKey ") shouldBe "mykey"
        word("小舟路", "MyKey") shouldBe "mykey"
        word("小舟路", " ") shouldBe "xzl"
        word("地铁","dt") shouldBe "dt"
    }
    "Leave an explicit invalid choice visible for validation" {
        val raw = word("小舟", "XZ9")
        PhraseTools.problem("小舟", raw, 10, null, emptyList()) shouldBe PhraseTools.Issue.CODE
    }
    "A suggested name avoids duplicate shortcuts and system dates" {
        val names = WordPreview(listOf(PersonalPhrases.Entry("Another", "XZ", 10)))
        names.letters("小舟","",map,true,false) shouldBe "xza"
        word("地铁") shouldBe "wdt"
    }
    "Already saved names are shown with the original letters" {
        val existing = PersonalPhrases.Entry("小舟", "boat", 42)
        val names = WordPreview(listOf(existing))
        names.letters("小舟", "", map, false, false) shouldBe "boat"
        names.isSaved(" 小舟 ", "boat") shouldBe true
        names.isSaved("小舟", "xz") shouldBe false
        names.letters("小舟", "xz", map, true, false) shouldBe "xz"
    }
    "No hidden save while the dictionary is loading or history is blocked" {
        empty.letters("小舟", "", map, false, false) shouldBe ""
        empty.letters("小舟", "aa", map, false, false) shouldBe "aa"
        empty.letters("小舟", "aa", map, true, true) shouldBe ""
        empty.letters("小舟", "", map, true, true) shouldBe ""
    }
    "Unsupported input cannot be silently shortened into a name" {
        for (s in listOf("https://example.org","test@example.org","a\tb","a".repeat(129),"#书签","123","")) {
            word(s) shouldBe ""
            word(s,"abc") shouldBe ""
        }
    }
    "Changing or clearing the name refreshes only the suggested letters" {
        listOf("小舟", "小舟路", "小舟", "", "OpenAI").map { word(it) } shouldBe listOf("xz","xzl","xz","","oai")
    }
    "Speaking, spelling, typing and managing names have distinct routes" {
        HelpTopic.find("我想整理自己的词典") shouldBe HelpTopic.BOOK
        HelpTopic.find("Where do I manage my words?") shouldBe HelpTopic.BOOK
        HelpTopic.find("I can't type this street") shouldBe HelpTopic.ADD
        HelpTopic.find("教它记住名字的写法") shouldBe HelpTopic.FIX
        HelpTopic.find("my name is wrong in dictation") shouldBe HelpTopic.FIX
        HelpTopic.find("my name is wrong when typing") shouldBe HelpTopic.ADD
    }
    "The shortcut editor uses a normal Latin field without changing password protection" {
        val main = sequenceOf("src/main", "app/src/main").map { java.io.File(it) }.first { it.isDirectory }.resolve("java/com/osfans/trime/unified")
        val code = main.resolve("PersonalPhrases.kt").readText().substringAfter("val code = field(if (wordMode)").substringBefore("val weight = field(")
        code.contains("TYPE_TEXT_VARIATION_VISIBLE_PASSWORD") shouldBe false
        code.contains("TYPE_TEXT_VARIATION_URI") shouldBe true
        code.contains("isSaveEnabled = false") shouldBe true
        main.resolve("PrivacyControls.kt").readText().contains("TYPE_TEXT_VARIATION_VISIBLE_PASSWORD -> true") shouldBe true
    }
    "Everyday requests reach a useful action" {
        HelpTopic.find("拼音找不到这个牌子") shouldBe HelpTopic.ADD
        HelpTopic.find("怎么让名字先出现") shouldBe HelpTopic.LEARN
        HelpTopic.find("想学怎么存常用句") shouldBe HelpTopic.PRACTICE
        HelpTopic.find("我想添加一句常说的话") shouldBe HelpTopic.PHRASE
    }
    "Keyboard position, sound and size are different settings" {
        HelpTopic.find("按键时能别响吗") shouldBe HelpTopic.FEEDBACK
        HelpTopic.find("让键盘变高一点") shouldBe HelpTopic.HEIGHT
        HelpTopic.find("How do I make this keyboard taller") shouldBe HelpTopic.HEIGHT
        HelpTopic.find("How to enable a floating keyboard") shouldBe HelpTopic.POSITION
        HelpTopic.find("Enable keyboard") shouldBe HelpTopic.START
    }
    "Find my words, add a street or change word order" {
        HelpTopic.find("个人词典从哪进") shouldBe HelpTopic.BOOK
        HelpTopic.find("Show my saved words and replies") shouldBe HelpTopic.BOOK
        HelpTopic.find("这条小路可以加进去吗") shouldBe HelpTopic.ADD
        HelpTopic.find("想让这个词排最前面") shouldBe HelpTopic.LEARN
        HelpTopic.find("能不能加一个街道名") shouldBe HelpTopic.ADD
    }
    "Find help for a reply without creating one" {
        HelpTopic.find("Can I keep a reply for later") shouldBe HelpTopic.PHRASE
        HelpTopic.find("Save my reply step by step") shouldBe HelpTopic.PRACTICE
        HelpTopic.find("saved words and custom replies") shouldBe HelpTopic.BOOK
    }
    "Everyday descriptions of setup and Pinyin visibility" {
        HelpTopic.find("怎么启用这个键盘") shouldBe HelpTopic.START
        HelpTopic.find("Help me set up the keyboard") shouldBe HelpTopic.START
        HelpTopic.find("拼音能藏起来吗") shouldBe HelpTopic.PINYIN
        HelpTopic.find("Turn off Pinyin display") shouldBe HelpTopic.PINYIN
    }
    "Size and sound do not require knowing the menu label" {
        HelpTopic.find("My keyboard is too small") shouldBe HelpTopic.HEIGHT
        HelpTopic.find("键盘安静点") shouldBe HelpTopic.FEEDBACK
        HelpTopic.find("Stop clicking while typing") shouldBe HelpTopic.FEEDBACK
        HelpTopic.find("What time is it") shouldBe null
        HelpTopic.find("请把音量调小") shouldBe null
    }
    "New suggestions create exactly one tappable entry when confirmed" {
        for (text in listOf("小舟", "OpenAI", "Google Drive", "Google 地铁")) {
            val code = word(text)
            val entry = PersonalPhrases.Entry(text, code, 10)
            val saved = PersonalPhrases.parse(PersonalPhrases.formatted(listOf(entry)))
            ReplyPractice.lookup(saved,code).lines shouldBe listOf(text)
            saved shouldBe listOf(entry)
        }
    }
})
