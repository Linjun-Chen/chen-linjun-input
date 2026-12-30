// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class CharReadingTest : StringSpec({
    val main = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
    val table = main.resolve("assets/rime/cn_dicts/8105.dict.yaml").useLines { PhraseTools.initials(it) }
    fun letters(text: String) = PhraseTools.wordLetters(text, table, emptySet())
    "A street or school name uses common readings" {
        letters("松林校区") shouldBe "slxq"
        letters("海棠西巷") shouldBe "htxx"
        letters("紫云社区") shouldBe "zysq"
    }
    "Names of businesses need common initials" {
        letters("一叶设计") shouldBe "yysj"
        letters("海风咖啡") shouldBe "hfkf"
        letters("银河工坊") shouldBe "yhgf"
    }
    "One character can mean walking or a bank" {
        letters("步行街") shouldBe "bxj"
        letters("交通银行") shouldBe "jtyh"
    }
    "Cities and counties can override a common character sound" {
        letters("重庆市") shouldBe "cqs"
        letters("厦门") shouldBe "xm"
        letters("单县") shouldBe "sx"
    }
    "New suggestions keep existing letter and calendar protections" {
        PhraseTools.wordLetters("厦门", table, setOf("XM")) shouldBe "xma"
        letters("地铁") shouldBe "wdt"
        letters("手机") shouldBe "wsj"
    }
    "Equal or missing counts keep the first sound" {
        PhraseTools.initials(sequenceOf("长\tchang\t2", "长\tzhang\t2"))['长'] shouldBe 'c'
        PhraseTools.initials(sequenceOf("重\tchong", "重\tzhong"))['重'] shouldBe 'c'
    }
    "A more common reading can be listed later" {
        PhraseTools.initials(sequenceOf("校\tjiao\t9100", "校\txiao\t623489"))['校'] shouldBe 'x'
        PhraseTools.initials(sequenceOf("校\txiao\t623489", "校\tjiao\t9100"))['校'] shouldBe 'x'
    }
    "Mixed names and punctuation preserve distinct word boundaries" {
        letters("Google 厦门") shouldBe "gxm"
        letters("Google Drive") shouldBe "gd"
        letters("重庆 AI") shouldBe "cqa"
    }
    "User letters take priority even over a recognized place" {
        WordPreview(emptyList()).letters("重庆","mycity",table,true,false) shouldBe "mycity"
        WordPreview(emptyList()).letters("厦门","",table,true,true) shouldBe ""
    }
    "Only the suggested code is affected" {
        val saved = listOf(PersonalPhrases.Entry("松林校区", "sljo", 10))
        WordPreview(saved).letters("松林校区", "", table, true, false) shouldBe "sljo"
        ReplyPractice.lookup(saved,"sljo").lines shouldBe listOf("松林校区")
        ReplyPractice.lookup(saved,"slxq").lines shouldBe emptyList()
    }
    "Huangpi uses the place reading in a street or district name" {
        letters("黄陂") shouldBe "hp"
        letters("黄陂区") shouldBe "hpq"
        letters("黎黄陂路") shouldBe "lhpl"
        letters("黄陂南路") shouldBe "hpnl"
    }
    "Other uses of the same character are not globally respelled" {
        WordReadings.at("池陂", 1, table) shouldBe table['陂']
        WordReadings.at("陂", 0, table) shouldBe table['陂']
        WordReadings.at("陂陀", 0, table) shouldBe 'p'
        letters("黄埔") shouldBe "hp"
    }
    "One street and several streets suggest the same short names" {
        val list = "武康路\n黎黄陂路\n黄陂南路"
        DraftShortcuts.prepare(list,emptyList(),table,false) shouldBe "wkl 武康路\nlhpl 黎黄陂路\nhpnl 黄陂南路"
        letters("武康路") shouldBe "wkl"
    }
    "Grouping is optional and preserves a free choice of letters" {
        DraftShortcuts.prepareWithStart("武康路\n黎黄陂路",emptyList(),table,false,"l") shouldBe "lwkl 武康路\nllhpl 黎黄陂路"
        WordPreview(emptyList()).letters("武康路","LWKL",table,true,false) shouldBe "lwkl"
    }
    "Existing shortcuts are not rewritten when a reading improves" {
        val saved=listOf(PersonalPhrases.Entry("黎黄陂路","lhbl",10))
        WordPreview(saved).letters("黎黄陂路","",table,true,false) shouldBe "lhbl"
        ReplyPractice.lookup(saved,"lhbl").lines shouldBe listOf("黎黄陂路")
        ReplyPractice.lookup(saved,"lhpl").lines shouldBe emptyList()
    }
    "Private mode never generates a suggested address shortcut" {
        WordPreview(emptyList()).letters("黎黄陂路","",table,true,true) shouldBe ""
        DraftShortcuts.prepare("黄陂路",emptyList(),table,true) shouldBe null
    }
    "Street help answers ordinary questions in both languages" {
        for (query in listOf("路名怎么打", "存一个常用路名", "路名只打首字母", "街道只打几个字母", "save a street", "street initials", "how to type a street name", "road shortcut")) {
            ProblemGuide.resolve(query) shouldBe GuideTask.STREET
        }
    }
    "Editing and dictation still have their own help" {
        ProblemGuide.resolve("修改简写") shouldBe GuideTask.EDIT
        ProblemGuide.resolve("语音听错路名") shouldBe GuideTask.MISHEARD
        ProblemGuide.resolve("手机上两个一样的词") shouldBe GuideTask.MISSING
        ProblemGuide.resolve("extra letter after shortcut") shouldBe GuideTask.MISSING
        ProblemGuide.resolve("street food recommendations") shouldBe null
    }
})
