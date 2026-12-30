// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.util.BitSet

class VoiceFixFormTest : StringSpec({
    val form = VoiceFixForm
    val saved = mapOf("新成" to "新城")
    fun check(input: String, goal: String = "小宇") = form.check(saved, null, input, goal)
    fun accept(vararg ids: Int) = BitSet().apply { ids.forEach { set(it) } }

    "one correct spelling accepts multiline aliases, empty lines and duplicates once" {
        val x = check(" 小羽 \r\n\n小雨\n小羽")
        x.issue shouldBe null
        x.heard shouldBe listOf("小羽", "小雨")
        DictationEditor.parseTerms(x.rules) shouldBe (saved + mapOf("小羽" to "小宇", "小雨" to "小宇"))
        form.preview(x, "请小羽转告小雨。", false, false).formatted shouldBe "请小宇转告小宇。"
    }
    "conflicts identify the original pasted line without partially saving" {
        val x = check("小羽\n\n新成")
        x.issue shouldBe VoiceFixForm.Issue.TAKEN
        x.line shouldBe 3
        x.entries shouldBe saved
        check("小宇").issue shouldBe VoiceFixForm.Issue.SAME
        check("小").issue shouldBe VoiceFixForm.Issue.WRONG
        check("  ").issue shouldBe VoiceFixForm.Issue.MISSING
    }
    "neither the name nor sentence is silently truncated" {
        check("红".repeat(49)).issue shouldBe VoiceFixForm.Issue.WRONG
        check("小余", "杨".repeat(49)).issue shouldBe VoiceFixForm.Issue.RIGHT
        check("A=B").issue shouldBe VoiceFixForm.Issue.WRONG
        check("A\tB").issue shouldBe VoiceFixForm.Issue.WRONG
        check("小余", "小\n宇").issue shouldBe VoiceFixForm.Issue.RIGHT
        runCatching { form.preview(check("小余"), "字".repeat(241), false, false) }.isFailure shouldBe true
    }
    "editing a spelling can add a variant without losing existing ones" {
        val y = form.check(saved, "新成", "新晨\n新成", "新辰")
        y.entries shouldBe mapOf("新晨" to "新辰", "新成" to "新辰")
        saved["新成"] shouldBe "新城"
        form.check(saved, "其他", "新成", "新辰").issue shouldBe VoiceFixForm.Issue.STALE
    }
    "fiftieth spelling fits and the next aborts the whole change" {
        val names = (1..49).associate { "原$it" to "词$it" }
        form.check(names, null, "小雨", "小宇").entries.size shouldBe 50
        val excess = form.check(names, null, "小雨\n小羽", "小宇")
        excess.issue shouldBe VoiceFixForm.Issue.FULL
        excess.entries shouldBe names
    }
    "try a sentence follows current mixed spacing and shows no automatic guess" {
        val x = check("白云Pro", "白芸Pro")
        val y = form.preview(x, "试试白云 pro。", false, true)
        y.raw shouldBe "试试白云 pro。"
        y.formatted shouldBe y.raw
        y.suggestion shouldBe "试试白芸 Pro。"
        form.preview(x, y.raw, false, false).suggestion shouldBe "试试白芸Pro。"
    }
    "choose the second word first then undo without changing raw" {
        val raw = "换掉青鸟 a i，再看看青鸟 ai。"
        val d = DictationEditor.draft(raw, null, "青鸟AI=青鸟助手", true)
        d.personalSuggestion shouldBe true
        d.withAcceptedTerms(accept(1)) shouldBe "换掉青鸟 a i，再看看青鸟助手。"
        d.withAcceptedTerms(accept(0, 1)) shouldBe "换掉青鸟助手，再看看青鸟助手。"
        d.withAcceptedTerms(accept()) shouldBe raw
        d.raw shouldBe raw
    }
    "no fuzzy replacements for conflicting or chained rules" {
        for (rules in listOf("青鸟AI=青鸟助手\n青鸟 ai=青鸟软件", "青鸟AI=青鸟助手\n青鸟助手=其他", "青鸟AI=青鸟助手\n助手=助理")) {
            val d = DictationEditor.draft("青鸟 a i。", null, rules, true)
            d.suggestions().size shouldBe 0
            d.formatted shouldBe d.raw
        }
    }
    "without terms, outside prose or in a quote the spelling is left alone" {
        val rules = "红书Plus=虹书Plus"
        DictationEditor.draft("红书 plus。", null, rules, false).personalSuggestion shouldBe false
        DictationEditor.draft("红书 plus。", null, "", true).personalSuggestion shouldBe false
        for (text in listOf("请照抄，红书 plus的例子。", "“红书 plus”", "逐字记录，红书 plus。")) {
            DictationEditor.draft(text, null, rules, true).suggestions().size shouldBe 0
        }
    }
    "protect terms inside paths contacts handles and file extensions" {
        val rule = "嘉南=佳南"
        for (v in listOf("https://qa.invalid/到嘉南去", "@联系嘉南呀", "qa+嘉南@demo.invalid", "嘉南.zip", "#嘉南见", "id=前嘉南后", "目录\\嘉南")) {
            val text = "保留 $v，明天去嘉南。"
            DictationEditor.draft(text, null, rule, true).formatted shouldBe "保留 $v，明天去佳南。"
            DictationEditor.termMatches(text, rule) shouldBe mapOf("嘉南" to 1)
        }
    }
    "a saved name inside its own longer result is left intact" {
        val d = DictationEditor.draft("到新城街，再到新城。", null, "新城=新城街", true)
        d.formatted shouldBe "到新城街，再到新城街。"
        DictationEditor.termMatches(d.raw, "新城=新城街") shouldBe mapOf("新城" to 1)
    }
    "English case and repeated spaces still work and a correct spelling is not a hit" {
        val text = "Get sara  ann and Sara Ann."
        val d = DictationEditor.draft(text, null, "sara ann=Sara Ann", true)
        d.formatted shouldBe "Get Sara Ann and Sara Ann."
        DictationEditor.termMatches(text, "sara ann=Sara Ann") shouldBe mapOf("sara ann" to 1)
    }
    "no spelling fix inside a longer English word or across a line break" {
        listOf("星火 mobileplus。", "星火\nmobile。", "星火 mobile2。", "星火 m o b i l e。").forEach {
            DictationEditor.draft(it, null, "星火Mobile=新火Mobile", true).personalSuggestion shouldBe false
        }
    }
    "do not learn personal guesses from the preview or log the typed sample" {
        val main = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
        val root = main.resolve("java/com/osfans/trime/unified")
        val code = root.resolve("InlineVoice.java").readText()
        code.contains("!result.formulaSuggestion && !result.personalSuggestion") shouldBe true
        code.contains("if (remaining >= 0) previewTerm(remaining);") shouldBe true
        val dialog = root.resolve("VoiceTermsDialog.kt").readText()
        dialog.contains("VoiceFixForm.preview(") shouldBe true
        dialog.contains("IME_FLAG_NO_PERSONALIZED_LEARNING") shouldBe true
        dialog.contains("isSaveEnabled = false") shouldBe true
        root.resolve("VoiceFixForm.kt").readText().contains("SharedPreferences") shouldBe false
    }
    "guide, practice, search and settings use the same terms in both languages" {
        val root = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
        val ui = root.resolve("java/com/osfans/trime/unified/UnifiedSettingsActivity.kt").readText()
        listOf("添加听错的词", "Add a misheard word", "教它写对名字", "Teach a name", "这是听错的字", "This was misheard", "misheard = text", "suggested = text", "Group.TERMS", "语音词典").forEach { ui.contains(it) shouldBe true }
    }
})
