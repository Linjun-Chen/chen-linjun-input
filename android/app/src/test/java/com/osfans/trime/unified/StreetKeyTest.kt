// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class StreetKeyTest : StringSpec({
    val assets = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }.resolve("assets")
    val lua = assets.resolve("rime/lua")
    val rule = lua.resolve("suishen_street_keys.lua").readText()
    val addr = lua.resolve("suishen_addresses.lua").readText()

    "Both languages explain how to narrow a street search without saving" {
        for (q in listOf("路名简拼", "路名首字母", "找一条路", "路名找不到", "街道简拼", "路名第一个字打全", "street shorthand", "road initials", "street abbreviation", "find a street")) {
            ProblemGuide.resolve(q) shouldBe GuideTask.STREET
        }
        for (s in listOf(GuideTask.STREET.tipZh, GuideTask.STREET.tipEn)) {
            s.contains("wkl") shouldBe true
            s.contains("wukl") shouldBe true
        }
    }
    "Voice and shortcut editing are still separate help topics" {
        ProblemGuide.resolve("语音听错路名") shouldBe GuideTask.MISHEARD
        ProblemGuide.resolve("修改简写") shouldBe GuideTask.EDIT
        ProblemGuide.resolve("how to clean a street") shouldBe null
    }
    "Road keys only run under the explicit full pinyin address setting" {
        for (gate in listOf("suishen_addresses", "rime_ice", "ascii_mode", "traditionalization",
            "_suishen_private", "_suishen_disable_lexicon", "ctx.caret_pos == #raw", "seg.start == 0", "seg._end == #env.engine.context.input",
            "if #raw<7 then", "short.offer(list,raw,env)", "short.duplicate(item,raw,state.added)")) {
            addr.contains(gate) shouldBe true
        }
    }
    "Short hints reserve the leading choices and never change learning or context" {
        for (gate in listOf("i>3 and free(c)", "strong and 2 or 1", "not real.type:match", "not c.type:match",
            "#raw < 3", "#raw > 11", "limit<5", "limit>9", "c._end~=#raw", "not endings")) rule.contains(gate) shouldBe true
        for (s in listOf("commit_text(", "set_option(", "update_entry(", "io.open", "os.execute", "loadfile(", "ctx.input=")) rule.contains(s) shouldBe false
    }
    "Street data is attributed and indexed without a city request" {
        val notice = assets.resolve("licenses/roads456.txt").readText()
        for (part in listOf("OpenStreetMap", "ODbL 1.0", "Geofabrik", "opendatacommons.org")) notice.contains(part) shouldBe true
        lua.listFiles()!!.count { it.name.startsWith("suishen_road_keys_") } shouldBe 32
    }
    "Each code has a single bounded bucket and one or two different labels" {
        val keys = HashSet<String>()
        val labels = HashSet<String>()
        for (n in 0 until 32) {
            val path = lua.resolve("suishen_road_keys_$n.lua")
            require(path.length() in 1L..240000L)
            val block = path.readText().substringAfter("return [==[|").substringBefore("|]==]")
            for (part in block.split('|')) {
                val code = part.substringBefore('=')
                val names = part.substringAfter('=').split('~')
                require(keys.add(code) && code.length in 3..11 && code.all { it in 'a'..'z' })
                require(code.fold(0) { x, c -> (131 * x + c.code) % 32 } == n)
                require(names.size in 1..2 && names.distinct() == names)
                for (s in names) {
                    require(s.length in 3..6 && s.length <= code.length && s.all { it in '一'..'鿿' })
                    labels.add(s)
                }
            }
        }
        keys.size shouldBe 115254
        labels.size shouldBe 96052
    }
    "Narrow street keys cover every stored spelling without keeping another list of first syllables" {
        val keys = HashSet<String>()
        val labels = HashSet<String>()
        for (i in 0 until 32) {
            val file = lua.resolve("suishen_road_focus_$i.lua")
            require(file.length() in 1L..100000L)
            val block = file.readText().substringAfter("return [==[|").substringBefore("|]==]")
            for (entry in block.split('|')) {
                val k = entry.substringBefore('=')
                require(keys.add(k) && k.length in 4..11 && k.all { it in 'a'..'z' })
                val slot = (k.take(1) + k.takeLast(3)).fold(0) { n, c -> (n * 131 + c.code) % 32 }
                require(slot == i && k.drop(1).any { it in "aeiouv" })
                val leads = mutableMapOf<String, Int>()
                for (label in entry.substringAfter('=').split('~')) {
                    val prefix = label.takeWhile { it in 'a'..'z' }
                    val word = label.drop(prefix.length)
                    require(prefix.length <= 5 && word.length in 3..6 && word.length < k.length)
                    require(word.all { it in '一'..'鿿' } && labels.add(word))
                    leads[prefix] = (leads[prefix] ?: 0) + 1
                    require(leads.getValue(prefix) <= 2)
                }
            }
        }
        keys.size shouldBe 73786
        labels.size shouldBe 132500
        val credit = assets.resolve("licenses/roads469.txt").readText()
        credit.contains("OpenStreetMap contributors, ODbL 1.0") shouldBe true
    }
    "Both languages explain the active address mode" {
        val off = TypingTips.streets(0)
        off.first.contains("无需定位") shouldBe true
        off.second.contains("No location") shouldBe true
        for (m in listOf(1, 2)) {
            val tips = TypingTips.streets(m)
            for (s in listOf(tips.first, tips.second)) {
                s.contains("wkl") shouldBe true
                s.contains(if (m == 1) "wkangl" else "wukangl") shouldBe true
            }
        }
    }
    "Show only the next relevant action for optional whole words" {
        for (on in listOf(false, true)) for (m in 0..2) {
            for (science in listOf(false, true)) for (sentences in listOf(false, true)) {
                val hint = TypingTips.extraWord(on, m, science, sentences)
                val active = on && m == 0 && science && sentences
                hint.first.contains("kdg") shouldBe active
                hint.second.contains("kdg") shouldBe active
                hint.first.contains("地址优先") shouldBe (on && m != 0)
                hint.second.contains("street names") shouldBe (on && m != 0)
                hint.first.contains("理科术语简拼") shouldBe (on && m == 0 && !science)
                hint.second.contains("More sentence choices") shouldBe (on && m == 0 && science && !sentences)
            }
        }
    }
    "Help with the second street syllable stays separate from dictation and phrases" {
        for (q in listOf("路名第二个字打全", "路名补拼", "street second syllable", "street spelling")) {
            ProblemGuide.resolve(q) shouldBe GuideTask.STREET
        }
        for (s in listOf(GuideTask.STREET.tipZh, GuideTask.STREET.tipEn)) {
            s.contains("wkangl") shouldBe true
        }
        ProblemGuide.resolve("语音听错路名") shouldBe GuideTask.MISHEARD
        ProblemGuide.resolve("我想修改简写") shouldBe GuideTask.EDIT
    }
    "Public road suggestions yield to an ambiguous or personal page" {
        for (s in listOf("personal(candidate.type)", "personal(actual.type)", "seen[candidate.text]", "not stable(list)",
            "custom_phrase", "suishen_shortcut", "#list<3", "i>3 and free(c)")) rule.contains(s) shouldBe true
    }
    "Whole word help resolves just the first actionable cause" {
        for (on in listOf(true, false)) for (street in 0..2) for (subject in listOf(true, false))
            for (sentence in listOf(true, false)) for (count in listOf(5, 7, 9)) for (fly in listOf(true, false)) {
                val step = TypingTips.wordStep(on, street, subject, sentence, count, fly)
                step.name shouldBe when {
                    !on -> "OFF"
                    street > 0 -> "STREETS"
                    !subject -> "SUBJECTS"
                    !sentence -> "SENTENCES"
                    fly -> "FLY"
                    count in listOf(5, 9) -> "COUNT"
                    else -> "READY"
                }
                (step == TypingTips.WordStep.SENTENCES) shouldBe TypingPanels.extraNeedsWords(on, street, subject, sentence)
            }
    }
    "Both languages suppress examples until the suggestion can work" {
        for (step in TypingTips.WordStep.entries) for (show in listOf(false, true)) {
            val (zh, en) = TypingTips.extraWord(step, show)
            for (line in listOf(zh, en)) {
                line.isNotBlank() shouldBe true
                line.contains("kdg") shouldBe (step == TypingTips.WordStep.READY && show)
                line.contains("shujufx") shouldBe (step == TypingTips.WordStep.READY && show)
            }
        }
    }
    "The quiet view explains the gesture without showing any shortcut or numbers" {
        val (zh, en) = TypingTips.extraWord(TypingTips.WordStep.READY, false)
        zh.contains("前两个字") shouldBe true
        en.contains("initials") shouldBe true
        listOf(zh,en).all { it.none(Char::isDigit) && '\n' !in it } shouldBe true
    }
    "Page size and Xiaohe instructions never ask to change both at once" {
        val page = TypingTips.extraWord(TypingTips.WordStep.COUNT, false)
        val fly = TypingTips.extraWord(TypingTips.WordStep.FLY, false)
        listOf(page.first, page.second).all { "7" in it } shouldBe true
        listOf(fly.first, fly.second).none { "7" in it } shouldBe true
        fly.first.contains("小鹤") shouldBe true
        fly.second.contains("Xiaohe") shouldBe true
    }
    "Explicit off survives the new default and existing priority wins" {
        InputOptions.streetChoice(0, false, null) shouldBe 3
        InputOptions.streetChoice(0, true, null) shouldBe 0
        for (saved in listOf(false, true)) for (hint in listOf(false, true, null)) {
            for (prior in 1..2) InputOptions.streetChoice(prior, saved, hint) shouldBe prior
            if (hint != null) InputOptions.streetChoice(0, saved, hint) shouldBe (if (hint) 3 else 0)
        }
    }
    "A private field or an explicit priority cannot opt into a street hint" {
        for (mode in 0..3) for (mask in 0..7) {
            InputOptions.allowStreetTail(mode, mask and 1 != 0, mask and 2 != 0, mask and 4 != 0) shouldBe
                (mode == 3 && mask == 1)
        }
    }
    "The same four street choices have distinct names and stable values" {
        val modes = TypingTips.streetOrder
        modes.sorted() shouldBe listOf(0, 1, 2, 3)
        modes.first() shouldBe 3
        modes.map { TypingTips.streetChoiceLabel(it).first }.distinct().size shouldBe 4
        modes.map { TypingTips.streetChoiceLabel(it).second }.distinct().size shouldBe 4
    }
    "Only a usable hint teaches the spelling in either language" {
        for (mode in 0..3) for (count in listOf(5,7,9)) for (fly in listOf(false,true)) for (examples in listOf(false,true)) {
            val step = TypingTips.streetStep(mode, fly, count)
            val tip = TypingTips.streetTip(mode, step, examples)
            val ready = mode != 0 && !fly && (mode != 3 || count == 7)
            (step == TypingTips.StreetStep.READY) shouldBe ready
            if (mode == 3) (tip != null) shouldBe true
            for (v in listOf(tip?.first.orEmpty(), tip?.second.orEmpty())) {
                ("wkl" in v) shouldBe (ready && examples)
                ("7" in v) shouldBe (mode == 3 && !fly && count != 7)
                if (mode == 3 && ready && !examples) v.contains('\n') shouldBe false
            }
        }
    }
    "Help search finds the tail option in both languages" {
        for (q in listOf("只在末尾提示","关闭路名提示","street hint","suggest at the end")) {
            ProblemGuide.resolve(q) shouldBe GuideTask.STREET
        }
    }
    "Tail hints keep priorities, learning, Space and the old seventh choice separate" {
        for (guard in listOf("_suishen_street_hint","suishen_addresses","_suishen_private","_suishen_disable_lexicon",
            "ctx.caret_pos~=#raw","selected_index","not stable(page)","not free(page[7])","#page==7","yield(c)")) {
            rule.contains(guard) shouldBe true
        }
        val last = lua.resolve("suishen_single_mixed.lua").readText()
        (last.indexOf("yield(item)") < last.indexOf("streets.lastHint")) shouldBe true
    }
    "A street cannot displace an indexed idiom in the last slot" {
        val data = lua.resolve("suishen_idiom_keys.lua").readText()
        for (word in listOf("百端待举", "敛声匿迹", "天长地久")) data.contains(":" + word + ";") shouldBe true
        val protect = rule.indexOf("if reservedWord(raw,page[7].text) then return end")
        (protect > rule.indexOf("local function lastWord(page,raw)") && protect < rule.indexOf("function M.lastHint")) shouldBe true
        rule.contains("words.preserved[text]") shouldBe true
        rule.contains("words[raw:sub(1,2)]") shouldBe true
    }
    "Detailed help explains why a street might not appear" {
        val detail = TypingTips.streets(InputOptions.STREET_TAIL)
        detail.first.contains("成语") shouldBe true
        detail.second.contains("idiom") shouldBe true
    }
})
