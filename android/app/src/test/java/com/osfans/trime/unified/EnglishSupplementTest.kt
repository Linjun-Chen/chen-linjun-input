// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.security.MessageDigest

class EnglishSupplementTest : StringSpec({
    val src = sequenceOf("src/main", "app/src/main")
        .map(::File).first { it.resolve("assets/rime").isDirectory }
    val root = src.resolve("assets/rime")
    val name = "suishen_english_supplement"
    val words = root.resolve("$name.dict.yaml")
    val rules = ReviewedLexicon.read(root.resolve("lua/$name.lua"))
    val english = root.resolve("melt_eng.custom.yaml").readText()

    "case-sensitive supplement shares the reviewed lower-case index" {
        val names=rules.substringAfter("local exactTerms = {}").substringAfter("for label in (\"").substringBefore("\"):gmatch").split(" ")
        names.size shouldBe 1641
        names.toSet().size shouldBe names.size
        names.groupBy { it.lowercase() }.size shouldBe 1628
        names.all { Regex("[a-zA-Z]{3,22}").matches(it) } shouldBe true
        listOf("WebP","WEBP","NVMe","NVME","eMMC","EMMC","DPO","iMovie","GoPro").forEach {
            names.contains(it) shouldBe true
        }
    }
    "standalone terms preserve privacy, learned results and exact casing" {
        val part=rules.substringAfter("local exactTerms = {}").substringBefore("local function surfacePage")
        for (gate in listOf("ctx.input~=raw", "ctx.caret_pos~=#raw","_suishen_private",
            "_suishen_disable_latin_rank", "_suishen_disable_english_completion","_suishen_disable_lexicon",
            "ascii_mode","segment.start==0","segment._end==#raw","segment:has_tag(\"abc\")",
            "protected(c)", "g.type:match(\"^user\")", "if #page==7 then flush() end",
            "page[at].text:lower()==raw","splitTerm(page[1],raw)", "added[c.text]"))
            part.contains(gate) shouldBe true
        rules.contains("local amend=terms and offerTerms(raw,terms,yield)") shouldBe true
        rules.contains("if amend then amend(nil) end") shouldBe true
        val marker=rules.substringAfter("elseif (not triplet_codes[raw] and activeTerms(").substringBefore("    end")
        marker.contains("""yield(surfaceCandidate(raw,"","suishen_form_seed"))""") shouldBe true
        marker.contains("surfaceCandidate(raw,raw,") shouldBe false
        rules.contains("""local label=exactForms(raw,ctx,env) and raw or """"") shouldBe true
    }
    "bundle the exact independent English table" {
        MessageDigest.getInstance("SHA-256").digest(words.readBytes())
            .joinToString("") { "%02x".format(it) } shouldBe
            "93ff714aa24adee65ff303f83a4c24a58243eaf28d869d3732e218a50ee4958e"
    }

    "use unique ordinary spellings and keep names capitalized at equal weight" {
        var previous = ""
        var ordinary = 0
        var capitalized = 0
        val valid = Regex("[a-z]{5,18}")
        words.useLines { lines ->
            lines.dropWhile { it != "..." }.drop(1).forEach {
                val fields = it.split('\t')
                require(fields.size == 3)
                val (label, code, weight) = fields
                require(valid.matches(code) && weight == "1" && code > previous)
                if (label == code) {
                    ordinary++
                } else {
                    require(label == code.replaceFirstChar { letter -> letter.uppercaseChar() })
                    capitalized++
                }
                previous = code
            }
        }
        ordinary shouldBe 16200
        capitalized shouldBe 1032
    }

    "do not replace any spelling or correction code" {
        val codes = words.readLines().dropWhile { it != "..." }.drop(1).map { it.split('\t')[1] }.toSet()
        val originals = listOf(
            "en_dicts/en.dict.yaml",
            "en_dicts/en_ext.dict.yaml",
            "en_dicts/suishen_english_exact.dict.yaml",
            "lua/english_spelling.tsv",
        )
        originals.forEach { file ->
            root.resolve(file).forEachLine { line ->
                if (!line.startsWith("#") && '\t' in line) {
                    require(line.split('\t', limit = 3).take(2).none { it.lowercase() in codes })
                }
            }
        }
    }

    "the secondary table stays out of keyboard selection and Chinese schemas" {
        val selector = "java/com/osfans/trime/ui/main/settings/schema/SchemaListFragment.kt"
        src.resolve(selector).readText().contains("filterNot { it.id == \"$name\" }") shouldBe true
        listOf("default.custom.yaml", "rime_ice.custom.yaml", "double_pinyin_flypy.custom.yaml").forEach {
            root.resolve(it).readText().contains(name) shouldBe false
        }
        root.resolve("$name.schema.yaml").readText().contains("dictionary: $name") shouldBe true
        english.contains("\"schema/dependencies/@next\": $name") shouldBe true
        english.contains("lua_translator@*$name") shouldBe true
    }

    "the supplement cannot share the personal database or bypass privacy" {
        val extra = english.substringAfter("  suishen_more:")
        extra.contains("enable_user_dict: false") shouldBe true
        extra.contains("personal_english") shouldBe false
        val append = english.indexOf("lua_filter@*$name*append")
        val origin = english.indexOf("lua_filter@*suishen_candidate_origin")
        val privacy = english.indexOf("lua_filter@*suishen_privacy")
        (append > english.indexOf("lua_filter@*suishen_english_spelling") && append < origin && origin < privacy) shouldBe true
        listOf("commit_text", "update_entry", "io.open", "os.execute").forEach { rules.contains(it) shouldBe false }
    }

    "suppress longer extras with completion disabled and respect composition bounds" {
        listOf(
            "ctx:get_option(\"_suishen_disable_english_completion\")",
            "if off and folded ~= code then return end",
            "segment.start ~= 0",
            "segment._end ~= #raw",
            "ctx.caret_pos ~= #raw",
            "ctx:get_option(\"ascii_mode\")",
            "#raw < 4",
            "not complete[extra.text]",
        ).forEach { rules.contains(it) shouldBe true }
    }

    "pin the verified crowded-menu ordering and deduplication filter" {
        // Check the complete current files, and also require the original
        // ordering code byte for byte after removing only the new adapter.
        fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
        hash(rules.toByteArray()) shouldBe "46bec44c6b170c71715accc7a8633f65ea198cee3b5665a55e28206696a9786b"
        val ranked = rules.removeRange(
            rules.indexOf("-- BEGIN explicit dictionary tap"),
            rules.indexOf("function M.surface(input,env)")
        ).replace("    local yield=explicitEndTap(raw,ctx,env.engine.schema,yield) or yield\n", "")
        hash(ranked.toByteArray()) shouldBe "5328418e0fd560f31ea26e2cd3e53ce7ad6c457ae14db6dcabcb8c5b9a43c024"
        val patch = root.resolve("lua/suishen_press.lua").readText()
        hash(patch.toByteArray()) shouldBe "bd0053f1e1d1a9b6b4d43b00f115a2da0ec984c3cd476ae9fe76b5520e5fd907"
        val press = patch
            .replace("    local partial, other, titleTail\n", "    local partial, other\n")
            .replace("        -- Reuse an existing proper name in its exact slot, even on a\n        -- full page. Only extend the span when it leaves one letter.\n        if not protected and titleTail then page[titleTail] = whole(raw,word) end\n", "")
            .replace("            if keepFirst and #page>0 and g and c.start==0 and c._end==#raw-1 and\n                    raw:sub(1,-2)==word:lower() and\n                    (g.type==\"table\" or g.type==\"phrase\" or g.type==\"completion\" or g.type==\"idiom\") then\n                titleTail = #page+1\n            end\n", "")
        hash(press.toByteArray()) shouldBe "856d0f02432719b7f7af6db84317004eb1d8e3f5664bd3c75471d9441cd7f13f"
        val previousPress = press
            .replace("    local name = titled[code]\n    if name then\n        -- Offer the dictionary casing only on tap. A newly eligible\n        -- lowercase input must never displace its existing Space choice.\n        return name:sub(1,1):upper()..name:sub(2), nil, code==raw\n    end\n", "    if code~=raw and titled[code] then return initial(titled[code]) end\n")
            .replace("    local word, second, keepFirst = target(raw,ctx,schema)\n", "    local word, second = target(raw,ctx,schema)\n")
            .replace("    local original = keepFirst or ctx:get_option(\"_suishen_allow_repeat_completion\")\n", "    local original = ctx:get_option(\"_suishen_allow_repeat_completion\")\n")
        hash(previousPress.toByteArray()) shouldBe "a62769fe4a2811d67b00695965e4f290885fc8cbfbb687030d0452c75f7a3df1"
        // Check the current file and the exact previous order after reversing only the repeat adapter.
        val alternatives = root.resolve("lua/suishen_alternatives.lua").readBytes()
        hash(alternatives) shouldBe "519b28d69f825ccd2c2636064b82a5a9a9a18dcb7a50f2e89d2cc19529c72816"
        val beforeRepeat = alternatives.decodeToString()
            .replace("    local seen, n, skip, literal = {}, 0, false, false", "    local seen, n, skip = {}, 0, false")
            .replace("            if n == 1 then literal = c.text == raw and c.start == 0 and c._end == #raw end\n", "")
            .replace("        if not block then\n            if literal and #raw >= 6 and #raw <= 17 and raw:match(\"^[a-z]+\$\") then\n                local word=require(\"suishen_typo\").repeat_word(raw,ctx,schema)\n                if word and not seen[word] then\n                    output(whole(raw,\"suishen_tap_spelling\",word))\n                end\n            end\n            return\n        end", "        if not block then return end")
        hash(beforeRepeat.toByteArray()) shouldBe "9aa2cd2e88683087ff1055c4742b8418086bd5a97bbfa85d9302342e47187133"
        hash(ReviewedLexicon.read(root.resolve("lua/suishen_edits.lua")).toByteArray()) shouldBe "96aec7b98a5b041ee45d1e3de1184eacab28fe2c9f531e9a6401ac956e47dd2e"
        val previous = ranked.replace("    -- BEGIN empty spelling bridge\nlocal function spellingSeed(raw,ctx,env,segment)\n        if #raw<5 or #raw>17 then return false end\n        if #raw>=6 and raw:match(\"^[a-z]+\$\")\n            and require(\"suishen_alternatives\").opens(raw,ctx,env.engine.schema,segment) then return true end\n        return require(\"suishen_press\").open(raw,ctx,env,segment)\n    end\n", "    -- BEGIN empty spelling bridge\nlocal function spellingSeed(raw,ctx,env,segment)\n        return #raw>=6 and #raw<=17 and raw:match(\"^[a-z]+\$\")\n            and require(\"suishen_alternatives\").opens(raw,ctx,env.engine.schema,segment)\n    end\n")
            .replace("    local press=require(\"suishen_press\").finish(raw,ctx,env.engine.schema,yield)\n    local yield=press or yield\n", "")
            .replace("    if press then press(nil) end\n", "")
        hash(previous.toByteArray()) shouldBe "17dbc636ec9623d007b296303206353118f901b3714b64682b8df7303ff2f922"
        val withoutBridge = previous.removeRange(
            previous.indexOf("    -- BEGIN empty spelling bridge"),
            previous.indexOf("function M.func(raw, segment, env)")
        ).replace("        or spellingSeed(raw,ctx,env,segment)\n", "")
            .replace("        and not spellingSeed(raw,ctx,env)\n", "")
        hash(withoutBridge.toByteArray()) shouldBe "b1afa161ac74867494502b4c2eff6042a55d1f779f6e843423dcacd1479bd4bc"
        val begin = withoutBridge.indexOf("    -- Preserve the existing filter order.")
        val end = withoutBridge.indexOf("    local spec=", begin)
        val legacy = withoutBridge.removeRange(begin, end).replace("    if tail then tail(nil) end\n", "")
        hash(legacy.toByteArray()) shouldBe
            "38810e163e27d5b2ae4bea27aba2fa0a8339ceeff88e9c351c29627d19a298ed"
        rules.contains("if empty and not other then send(empty) end") shouldBe true
        rules.contains("if cand.type~=\"suishen_empty_head\" and cand.type~=\"suishen_form_seed\" then other=true end") shouldBe true
        rules.contains("if n==0 then offer() end") shouldBe true
        rules.contains("if not tr then return offer() end") shouldBe true
    }

    "reserve the last visible slot only for an exact match" {
        val exact = rules.substringAfter("local function finish()").substringBefore("local function flush()")
        exact.contains("extra.text:lower() == folded") shouldBe true
        exact.contains("send(extra)") shouldBe true
        rules.contains("return appendOriginal(input,env,yield)") shouldBe true
        rules.contains("local accept=spec and surfacePage(raw,spec,sink)") shouldBe true
        rules.contains("function M.surface(input,env)") shouldBe true
        rules.contains("table.insert(top,1,offer(raw,") shouldBe true
        rules.contains("top[k],top[j]=top[j],top[k]") shouldBe true
        exact.contains("ipairs(pending)") shouldBe true
        rules.contains("if checking and count >= 7 then") shouldBe true
        rules.contains("#pending == 26") shouldBe true
        rules.contains("if learned(cand) or cand.text:lower() == folded then") shouldBe true
    }

    "do not collapse explicit spelling options or learned candidates" {
        rules.contains("correction == cand.text and cand.start == 0 and not learned(cand)") shouldBe true
        rules.contains("if cand.type == \"suishen_spelling\" then correction = cand.text end") shouldBe true
        listOf("user_phrase", "user_table", "user_entry").forEach {
            rules.contains("kind == \"$it\"") shouldBe true
        }
    }

    "Space examples distinguish keeping, correcting and completing in both languages" {
        val (zh, en) = TypingTips.repeatedLetterHelp(true, true)
        for (sample in listOf("inputt", "input", "inputting")) {
            zh.contains(sample) shouldBe true
            en.contains(sample) shouldBe true
        }
        zh.contains("按空格保留 inputt") shouldBe true
        en.contains("Space keeps inputt") shouldBe true
    }
    "Compact help stays brief and turning the setting off explains the usual first choice" {
        val brief = TypingTips.repeatedLetterHelp(true, false)
        (brief.first.length < 30 && brief.second.length < 100) shouldBe true
        for (examples in listOf(true, false)) {
            val (zh, en) = TypingTips.repeatedLetterHelp(false, examples)
            zh.contains("原来的第一项") shouldBe true
            en.contains("usual first choice") shouldBe true
        }
    }
    "The optional end-letter guard is on by default and cleared on reset" {
        val app = src.resolve("java/com/osfans/trime")
        val prefs = app.resolve("unified/InputOptions.kt").readText()
        prefs.contains("getBoolean(\"protect_repeated_letter\", true)") shouldBe true
        prefs.contains("remove(\"protect_repeated_letter\")") shouldBe true
        val ime = app.resolve("ime/core/TrimeInputMethodService.kt").readText()
        ime.contains("setRuntimeOption(\"_suishen_allow_repeat_completion\", !keepRepeat)") shouldBe true
        app.resolve("unified/UnifiedSettingsActivity.kt").readText().contains("setProtectRepeatedLetter(this, it)") shouldBe true
    }
    "Repeated press suggestions are bounded, opt out of private fields and do not use learned data" {
        val code = root.resolve("lua/suishen_press.lua").readText()
        for (gate in listOf("schema.schema_id~=\"melt_eng\"", "_suishen_disable_english_correction",
            "_suishen_private", "_suishen_disable_lexicon", "seg.start~=0", "seg._end~=#raw",
            "ctx.caret_pos~=#raw", "if not protected and n<7", "n+need<=7",
            "g.type:match(\"^user\")", "c.type:match(\"^user\")", "raw:byte(-1)==raw:byte(-2)")) {
            code.contains(gate) shouldBe true
        }
        for (forbidden in listOf("io.open", "commit_text", "update_entry", "os.execute", "user_data_dir")) {
            code.contains(forbidden) shouldBe false
        }
    }

    "Practice follows the actual Space preference without changing the tap choices" {
        val protect = TypingTips.spellingExample(0, true)
        val usual = TypingTips.spellingExample(0, false)
        protect.space shouldBe "inputt"
        usual.space shouldBe "inputting"
        protect.choices shouldBe usual.choices
        protect.choices.map { it.first } shouldBe listOf("input", "inputting")
    }
    "A lowercase repeated name can be corrected by tap without rewriting Space" {
        for (keep in listOf(true, false)) {
            val page = TypingTips.spellingExample(1, keep)
            page.space shouldBe "jjohn"
            page.choices.single().first shouldBe "John"
        }
        val code = root.resolve("lua/suishen_press.lua").readText()
        code.contains("local original = keepFirst or ctx:get_option") shouldBe true
        code.contains("local name = titled[code]") shouldBe true
    }
    "Similar words retain their original meanings and the practice copy is bilingual" {
        val last = TypingTips.spellingExample(2, true)
        last.choices.map { it.first } shouldBe listOf("weather", "whether")
        last.space shouldBe "wheather"
        for (index in 0..2) {
            val row = TypingTips.spellingExample(index, true)
            for (text in listOf(row.prompt, row.next) + row.choices.map { it.second }) {
                text.first.isNotBlank() shouldBe true
                text.second.isNotBlank() shouldBe true
            }
        }
    }
    "Practice reads preferences but cannot save or submit anything" {
        val source = src.resolve("java/com/osfans/trime/unified/UnifiedSettingsActivity.kt").readText()
        val body = source.substringAfter("private fun spellingLesson()").substringBefore("\n    }\n")
        body.contains("InputOptions.protectRepeatedLetter(this)") shouldBe true
        body.contains("TypingTips.spellingExample(index, keepTyped)") shouldBe true
        for (item in listOf("InputOptions.set", "commitText(", "sendBroadcast(", "getTextBeforeCursor(")) {
            body.contains(item) shouldBe false
        }
    }

    "Existing title candidates consume the trailing duplicate without changing their slot" {
        val code = root.resolve("lua/suishen_press.lua").readText()
        code.contains("if keepFirst and #page>0 and g and c.start==0 and c._end==#raw-1") shouldBe true
        code.contains("raw:sub(1,-2)==word:lower()") shouldBe true
        code.contains("if not protected and titleTail then page[titleTail] = whole(raw,word) end") shouldBe true
    }
    "A dictionary tap covers only a duplicated final letter, never a new spelling" {
        val tap = rules.substringAfter("-- BEGIN explicit dictionary tap").substringBefore("-- END explicit dictionary tap")
        for (guard in listOf("pos>1", "pos<=width", "raw:byte(-1)~=raw:byte(-2)", "c.start==0",
            "c._end==n-1", "c.text:lower()==stem", "g.start==0", "g._end==n-1", "g.text==c.text",
            "not c.type:match(\"^user\")", "c.text,c.comment", "word.preedit=raw")) {
            tap.contains(guard) shouldBe true
        }
        tap.contains("send(word)\n                return") shouldBe true
        tap.contains("_suishen_disable_english_correction") shouldBe false
    }
    "The tap is unavailable outside a complete and public English word" {
        val tap = rules.substringAfter("-- BEGIN explicit dictionary tap").substringBefore("-- END explicit dictionary tap")
        for (gate in listOf("melt_eng", "ascii_mode", "_suishen_private", "_suishen_disable_lexicon",
            "ctx.input~=raw", "ctx.caret_pos~=n", "seg.start~=0", "seg._end~=n", "seg:has_tag(\"abc\")")) {
            tap.contains(gate) shouldBe true
        }
    }
    "Simple and Full explain selecting existing words without offering disabled corrections" {
        val simple = TypingTips.spellingHelp(false, false)
        val full = TypingTips.spellingHelp(false, true)
        for (tip in listOf(simple, full)) {
            tip.first.contains("空格") shouldBe true
            tip.second.contains("Space") shouldBe true
        }
        (simple.first.length < full.first.length && simple.second.length < full.second.length) shouldBe true
        full.first.contains("删掉") shouldBe true
        full.second.contains("delete") shouldBe true
    }
})
